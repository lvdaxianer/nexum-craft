package com.nexumcraft.platform.session.monitor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.project.service.ProjectException;
import com.nexumcraft.platform.session.domain.SessionBindingStatus;
import com.nexumcraft.platform.session.repository.SessionBindingRepository;
import com.nexumcraft.platform.session.web.SessionMonitorItemResponse;
import com.nexumcraft.platform.session.repository.ConversationSessionRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * 验证会话监控聚合服务的跨来源合并、优先级排序、降级复用、TTL/单飞缓存与权限范围传递。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
class SessionMonitorServiceTest {
    private static final String PLATFORM_ID = "monitor-service-platform";
    private static final Instant BASE_TIME = Instant.parse("2026-12-26T12:00:00Z");

    private SessionMonitorCandidateLoader loader;
    private SessionMonitorStateGateway gateway;
    private SessionMonitorCache cache;
    private SessionMonitorService service;
    private AtomicReference<Instant> nowRef;
    private AtomicReference<List<SessionMonitorCandidate>> candidatesRef;
    private Map<String, CompletableFuture<RuntimeMonitorSnapshot>> gatewayAnswers;

    /**
     * 初始化真实缓存与模拟加载器/网关。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @BeforeEach
    void setUp() {
        loader = org.mockito.Mockito.mock(SessionMonitorCandidateLoader.class);
        gateway = org.mockito.Mockito.mock(SessionMonitorStateGateway.class);
        nowRef = new AtomicReference<>(BASE_TIME);
        cache = new SessionMonitorCache(() -> nowRef.get(), 2500L, 0L);
        service = new SessionMonitorService(loader, new SessionMonitorAggregator(gateway, cache), cache);
        candidatesRef = new AtomicReference<>(List.of());
        gatewayAnswers = new ConcurrentHashMap<>();
        when(loader.load(any(SessionMonitorCandidateQuery.class))).thenAnswer(inv -> candidatesRef.get());
        when(gateway.fetchState(any(String.class))).thenAnswer(inv ->
                gatewayAnswers.getOrDefault(inv.getArgument(0), CompletableFuture.completedFuture(snapshot("idle", 0, 0))));
    }

    /**
     * 两类来源合并且 ID 字段互不混用，分页切片计算 hasNext 正确。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void mergesBothSourcesWithCorrectIdentifiersAndPaginationSlice() {
        candidatesRef.set(List.of(workspaceCandidate("ws-1", BASE_TIME.minusSeconds(30)), quickCandidate("q-1", BASE_TIME)));
        gatewayAnswers.put("rt-ws-1", CompletableFuture.completedFuture(snapshot("running", 0, 0)));

        var page0 = service.list(actor(false), 0, 1);
        var page1 = service.list(actor(false), 1, 1);

        assertThat(page0.items()).hasSize(1);
        assertThat(page0.hasNext()).isTrue();
        assertThat(page1.items()).hasSize(1);
        assertThat(page1.hasNext()).isFalse();
        assertThat(page0.items().get(0).kind()).isEqualTo(SessionMonitorKind.WORKSPACE);
        assertThat(page0.items().get(0).workspaceId()).isNotNull();
        assertThat(page0.items().get(0).projectId()).isNotNull();
        assertThat(page0.items().get(0).conversationSessionId()).isNull();
        var quickItem = page1.items().get(0);
        assertThat(quickItem.kind()).isEqualTo(SessionMonitorKind.QUICK);
        assertThat(quickItem.workspaceId()).isNull();
        assertThat(quickItem.projectId()).isNull();
        assertThat(quickItem.conversationSessionId()).isNotNull();
    }

    /**
     * 排序优先待审批/待提问，再按运行/失败/完成排序，同级按活动时间和稳定键。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void sortsByAttentionPriorityThenRecencyAndStableKey() {
        candidatesRef.set(List.of(
                candidate("a-done", "t-done", SessionMonitorKind.QUICK, BASE_TIME),
                candidate("b-run-old", "t-run-old", SessionMonitorKind.QUICK, BASE_TIME.minusSeconds(20)),
                candidate("c-wait-q", "t-wait-q", SessionMonitorKind.QUICK, BASE_TIME.minusSeconds(40)),
                candidate("d-wait-p", "t-wait-p", SessionMonitorKind.WORKSPACE, BASE_TIME.minusSeconds(60)),
                candidate("e-run-new", "t-run-new", SessionMonitorKind.WORKSPACE, BASE_TIME)));
        gatewayAnswers.put("t-done", CompletableFuture.completedFuture(snapshot("completed", 0, 0)));
        gatewayAnswers.put("t-run-old", CompletableFuture.completedFuture(snapshot("running", 0, 0)));
        gatewayAnswers.put("t-run-new", CompletableFuture.completedFuture(snapshot("running", 0, 0)));
        gatewayAnswers.put("t-wait-q", CompletableFuture.completedFuture(snapshot("running", 0, 1)));
        gatewayAnswers.put("t-wait-p", CompletableFuture.completedFuture(snapshot("running", 1, 0)));

        var page = service.list(actor(false), 0, 10);

        assertThat(page.items()).extracting(item -> item.key()).containsExactly(
                "workspace:" + "d-wait-p", "quick:c-wait-q", "workspace:e-run-new", "quick:b-run-old", "quick:a-done");
        assertThat(page.items()).extracting(item -> item.status()).containsExactly(
                SessionMonitorStatus.WAITING_APPROVAL, SessionMonitorStatus.WAITING_QUESTION,
                SessionMonitorStatus.RUNNING, SessionMonitorStatus.RUNNING, SessionMonitorStatus.COMPLETED);
        assertThat(page.hasNext()).isFalse();
    }

    /**
     * 下游超时后用最近成功快照降级并标记 stale=true，无快照失败候选跳过且不影响其它项。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void fallsBackToLastKnownSnapshotOnPartialFailureWithoutFailingBatch() {
        var first = candidate("good", "rt-good", SessionMonitorKind.QUICK, BASE_TIME);
        var second = candidate("flaky", "rt-flaky", SessionMonitorKind.WORKSPACE, BASE_TIME.minusSeconds(1));
        candidatesRef.set(List.of(first, second));
        gatewayAnswers.put("rt-good", CompletableFuture.completedFuture(snapshot("running", 0, 0)));
        gatewayAnswers.put("rt-flaky", CompletableFuture.completedFuture(snapshot("running", 0, 0)));
        assertThat(service.list(actor(false), 0, 10).items()).allMatch(item -> !item.stale());

        nowRef.set(nowRef.get().plusSeconds(10));
        var unknownFailure = candidate("unknown", "rt-unknown", SessionMonitorKind.QUICK, BASE_TIME.plusSeconds(5));
        candidatesRef.set(List.of(first, second, unknownFailure));
        gatewayAnswers.put("rt-flaky", failedTimeout());
        gatewayAnswers.put("rt-unknown", failedTimeout());
        gatewayAnswers.put("rt-good", CompletableFuture.completedFuture(snapshot("running", 0, 0)));

        var degraded = service.list(actor(false), 0, 10);
        assertThat(degraded.items()).extracting(item -> item.key())
                .containsExactlyInAnyOrder(first.key(), second.key());
        assertThat(degraded.items()).filteredOn(item -> item.key().equals(second.key()))
                .allMatch(item -> item.stale());
        assertThat(degraded.items()).filteredOn(item -> item.key().equals(first.key()))
                .allMatch(item -> !item.stale());
    }

    /**
     * 所有下游均失败且无任何快照时返回空列表而不是抛出 5xx 异常。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void returnsEmptyPageWhenAllDownstreamRequestsFailWithoutHistory() {
        candidatesRef.set(List.of(quickCandidate("q1", BASE_TIME)));
        gatewayAnswers.put("rt-q1", failedTimeout());
        var result = service.list(actor(false), 0, 10);
        assertThat(result.items()).isEmpty();
        assertThat(result.hasNext()).isFalse();
    }

    /**
     * TTL 内命中页面缓存，跨用户缓存隔离并正确传递 platformWide 标志。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void cachesWithinTtlSeparatesByActorAndPassesPlatformWideFlag() {
        var item = quickCandidate("q-cache", BASE_TIME);
        candidatesRef.set(List.of(item));
        var alice = actor(false);
        service.list(alice, 0, 10);
        service.list(alice, 0, 10);
        verify(gateway, times(1)).fetchState("rt-q-cache");

        var bob = new AuthenticatedUser(
                TestIds.id(99L), PLATFORM_ID, "bob", Set.of(), Set.of("menu:sessions"));
        service.list(bob, 0, 10);
        verify(gateway, times(2)).fetchState("rt-q-cache");

        ArgumentCaptor<SessionMonitorCandidateQuery> captor = ArgumentCaptor.forClass(SessionMonitorCandidateQuery.class);
        verify(loader, org.mockito.Mockito.atLeast(2)).load(captor.capture());
        assertThat(captor.getAllValues()).allMatch(q -> q.platformId().equals(PLATFORM_ID) && !q.platformWide());
        assertThat(captor.getAllValues().get(0).actorId()).isEqualTo(alice.id());

        var admin = new AuthenticatedUser(
                TestIds.id(100L), PLATFORM_ID, "admin", Set.of("platform-admin"), Set.of());
        service.list(admin, 0, 10);
        verify(loader, org.mockito.Mockito.atLeast(3)).load(captor.capture());
        assertThat(captor.getValue().platformWide()).isTrue();
    }

    /**
     * 缓存 singleFlight 对并发加载复用同一加载器调用与结果 future。
     *
     * @throws Exception 异步读取异常
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void singleFlightCoalescesConcurrentLoads() throws Exception {
        var spec = new SessionMonitorQuerySpec(PLATFORM_ID, TestIds.id(1L), false, 0, 10);
        var source = new CompletableFuture<com.nexumcraft.platform.session.web.SessionMonitorPageResponse>();
        var calls = new java.util.concurrent.atomic.AtomicInteger(0);
        Supplier<CompletableFuture<com.nexumcraft.platform.session.web.SessionMonitorPageResponse>> supplier = () -> {
            calls.incrementAndGet();
            return source;
        };

        var first = cache.singleFlight(spec, supplier);
        var second = cache.singleFlight(spec, supplier);
        assertThat(first).isSameAs(second);
        assertThat(calls.get()).isEqualTo(1);

        source.complete(new com.nexumcraft.platform.session.web.SessionMonitorPageResponse(List.of(), 0, 10, false));
        assertThat(first.get(1, TimeUnit.SECONDS)).isEqualTo(second.get(1, TimeUnit.SECONDS));
        assertThat(cache.findPage(spec)).isPresent();
    }

    /**
     * 防御性参数校验拒绝越界 page/size 且不访问下游。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void validatesPaginationBoundsDefensively() {
        assertThatThrownBy(() -> service.list(actor(false), -1, 10)).isInstanceOf(ProjectException.class);
        assertThatThrownBy(() -> service.list(actor(false), 0, 11)).isInstanceOf(ProjectException.class);
        verify(loader, never()).load(any());
        verify(gateway, never()).fetchState(any());
    }

    /**
     * 构造普通或管理员测试主体。
     *
     * @param admin 是否平台管理员角色
     * @return 已认证主体
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private AuthenticatedUser actor(boolean admin) {
        return new AuthenticatedUser(
                TestIds.id(1L), PLATFORM_ID, "alice", admin ? Set.of("platform-admin") : Set.of(), Set.of("menu:sessions"));
    }

    /**
     * 构造快速会话候选。
     *
     * @param suffix 键与运行时 ID 后缀
     * @param updatedAt 活动时间
     * @return 候选记录
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private SessionMonitorCandidate quickCandidate(String suffix, Instant updatedAt) {
        return candidate(suffix, "rt-" + suffix, SessionMonitorKind.QUICK, updatedAt);
    }

    /**
     * 构造工作区会话候选。
     *
     * @param suffix 键与运行时 ID 后缀
     * @param updatedAt 活动时间
     * @return 候选记录
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private SessionMonitorCandidate workspaceCandidate(String suffix, Instant updatedAt) {
        return candidate(suffix, "rt-" + suffix, SessionMonitorKind.WORKSPACE, updatedAt);
    }

    /**
     * 按来源构造统一候选记录。
     *
     * @param suffix 键后缀
     * @param runtimeId Runtime 会话 ID
     * @param kind 来源类型
     * @param updatedAt 活动时间
     * @return 候选记录
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private SessionMonitorCandidate candidate(
            String suffix, String runtimeId, SessionMonitorKind kind, Instant updatedAt) {
        boolean isWorkspace = kind == SessionMonitorKind.WORKSPACE;
        String prefix = isWorkspace ? "workspace:" : "quick:";
        return new SessionMonitorCandidate(
                kind, prefix + suffix, isWorkspace ? TestIds.id(7L) : null,
                isWorkspace ? TestIds.id(8L) : null, isWorkspace ? null : TestIds.id(9L),
                runtimeId, "title-" + suffix, updatedAt);
    }

    /**
     * 构造下游快照记录。
     *
     * @param sessionStatus 会话运行状态字符串
     * @param permissions 待审批数量
     * @param questions 待提问数量
     * @return 快照记录
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private RuntimeMonitorSnapshot snapshot(String sessionStatus, int permissions, int questions) {
        return new RuntimeMonitorSnapshot(
                sessionStatus, permissions, questions,
                permissions > 0 ? "bash 执行" : "", questions > 0 ? "请选择环境" : "",
                "目标进展文本", "running".equals(sessionStatus) ? "running" : "final",
                "running".equals(sessionStatus) ? BASE_TIME : null, 10L);
    }

    /**
     * 构造异常完成的超时 future。
     *
     * @return 以超时原因失败的 future
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private CompletableFuture<RuntimeMonitorSnapshot> failedTimeout() {
        return CompletableFuture.failedFuture(new RuntimeMonitorFetchException("timeout", new TimeoutException(), true));
    }

    /**
     * 最近目标列表按请求顺序返回，与基础候选重叠时同一 Runtime 会话只拉取一次状态。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void returnsRecentItemsInRequestedOrderWithSingleRuntimeFetchOnOverlap() {
        UUID quickUuid = UUID.randomUUID();
        UUID wsUuid = UUID.randomUUID();
        String quickKey = "quick:" + quickUuid;
        String wsKey = "workspace:" + wsUuid;
        SessionMonitorCandidate quickCand = candidate(quickUuid.toString(), "rt-overlap", SessionMonitorKind.QUICK, BASE_TIME);
        SessionMonitorCandidate wsCand = workspaceCandidateWithUuid(wsUuid, "rt-recent-ws");
        candidatesRef.set(List.of(quickCand));
        when(loader.loadRecent(any(SessionMonitorCandidateQuery.class), any(), any()))
                .thenReturn(List.of(wsCand, quickCand));
        gatewayAnswers.put("rt-overlap", CompletableFuture.completedFuture(snapshot("completed", 0, 0)));
        gatewayAnswers.put("rt-recent-ws", CompletableFuture.completedFuture(snapshot("idle", 0, 0)));

        var page = service.list(actor(false), 0, 10, List.of(quickKey, wsKey, quickKey));

        assertThat(page.recentItems()).extracting(SessionMonitorItemResponse::key)
                .containsExactly(quickKey, wsKey);
        verify(gateway, times(1)).fetchState("rt-overlap");
        verify(gateway, times(1)).fetchState("rt-recent-ws");
    }

    /**
     * 原始 recentKeys 超过上限立即拒绝且不触发候选加载或下游聚合。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void rejectsOverLimitRecentKeysWithoutAggregation() {
        List<String> eleven = java.util.stream.IntStream.range(0, 11)
                .mapToObj(i -> "quick:" + UUID.randomUUID())
                .toList();
        assertThatThrownBy(() -> service.list(actor(false), 0, 10, eleven))
                .isInstanceOf(ProjectException.class);
        verify(loader, never()).load(any(SessionMonitorCandidateQuery.class));
        verify(gateway, never()).fetchState(any(String.class));
    }

    /**
     * 不同 recentKeys 集合不共享页缓存，且加载器未返回的无权限目标不出现在 recentItems。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void isolatesCacheByRecentKeysAndOmitsUnresolvedTargets() {
        UUID ownedUuid = UUID.randomUUID();
        UUID secondUuid = UUID.randomUUID();
        String ownedKey = "quick:" + ownedUuid;
        String secondKey = "quick:" + secondUuid;
        String missingKey = "quick:" + UUID.randomUUID();
        candidatesRef.set(List.of());
        when(loader.loadRecent(any(SessionMonitorCandidateQuery.class), any(), any()))
                .thenReturn(List.of(candidate(ownedUuid.toString(), "rt-owned", SessionMonitorKind.QUICK, BASE_TIME)))
                .thenReturn(List.of(candidate(secondUuid.toString(), "rt-second", SessionMonitorKind.QUICK, BASE_TIME)));

        var first = service.list(actor(false), 0, 10, List.of(ownedKey, missingKey));
        var secondPage = service.list(actor(false), 0, 10, List.of(secondKey));
        var firstCached = service.list(actor(false), 0, 10, List.of(ownedKey, missingKey));

        assertThat(first.recentItems()).extracting(SessionMonitorItemResponse::key).containsExactly(ownedKey);
        assertThat(secondPage.recentItems()).extracting(SessionMonitorItemResponse::key).containsExactly(secondKey);
        assertThat(firstCached.recentItems()).extracting(SessionMonitorItemResponse::key).containsExactly(ownedKey);
        verify(loader, times(2)).loadRecent(any(SessionMonitorCandidateQuery.class), any(), any());
    }

    /**
     * 构造指定 UUID 与 Runtime ID 的工作区候选。
     *
     * @param wsUuid 工作区 UUID
     * @param runtimeId Runtime 会话 ID
     * @return 工作区候选
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private SessionMonitorCandidate workspaceCandidateWithUuid(UUID wsUuid, String runtimeId) {
        return new SessionMonitorCandidate(
                SessionMonitorKind.WORKSPACE, "workspace:" + wsUuid, TestIds.id(70L), wsUuid, null,
                runtimeId, "最近工作区", BASE_TIME);
    }

}
