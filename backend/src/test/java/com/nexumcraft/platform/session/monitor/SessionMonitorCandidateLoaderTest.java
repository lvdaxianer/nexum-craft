package com.nexumcraft.platform.session.monitor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.session.repository.ConversationSessionRepository;
import com.nexumcraft.platform.session.repository.SessionBindingRepository;
import java.time.Instant;
import java.util.Comparator;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

/**
 * 验证候选加载器向两个仓储传递相同的 Pageable LIMIT 并按活跃度合并截断到 32 条。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
class SessionMonitorCandidateLoaderTest {
    /**
     * 验证单页上限参数与跨来源合并后的数量封顶和稳定排序。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void capsEachSourceSqlLimitAndMergesTop32ByUpdatedAt() {
        SessionBindingRepository bindingRepo = org.mockito.Mockito.mock(SessionBindingRepository.class);
        ConversationSessionRepository sessionRepo = org.mockito.Mockito.mock(ConversationSessionRepository.class);
        SessionMonitorCandidateLoader loader = new SessionMonitorCandidateLoader(bindingRepo, sessionRepo);
        SessionMonitorCandidateQuery query = new SessionMonitorCandidateQuery("platform-x", TestIds.id(1L), false);
        Instant base = Instant.parse("2026-12-26T12:00:00Z");

        when(bindingRepo.findMonitorCandidates(eq(query), org.mockito.ArgumentMatchers.any(Pageable.class)))
                .thenReturn(workspaceRows(base));
        when(sessionRepo.findMonitorCandidates(eq(query), org.mockito.ArgumentMatchers.any(Pageable.class)))
                .thenReturn(quickRows(base));

        List<SessionMonitorCandidate> merged = loader.load(query);

        verify(bindingRepo).findMonitorCandidates(eq(query), eq(PageRequest.of(0, 16)));
        verify(sessionRepo).findMonitorCandidates(eq(query), eq(PageRequest.of(0, 16)));
        assertThat(merged).hasSize(SessionMonitorConstants.MAX_CANDIDATES);
        assertThat(merged).isSortedAccordingTo(Comparator.comparing(SessionMonitorCandidate::updatedAt).reversed());
        assertThat(merged.stream().filter(c -> c.kind() == SessionMonitorKind.WORKSPACE).count()).isEqualTo(16);
        assertThat(merged.stream().filter(c -> c.kind() == SessionMonitorKind.QUICK).count()).isEqualTo(16);
    }

    /**
     * 构造 16 条工作区候选投影。
     *
     * @param base 基准时间
     * @return 工作区候选列表
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private List<WorkspaceMonitorCandidate> workspaceRows(Instant base) {
        List<WorkspaceMonitorCandidate> rows = new ArrayList<>(16);
        for (int i = 0; i < 16; i++) {
            rows.add(new WorkspaceMonitorCandidate(
                    TestIds.id(100 + i), TestIds.id(200 + i), "ws-" + i, "rt-w-" + i, base.minusSeconds(i * 2L)));
        }
        return rows;
    }

    /**
     * 构造 16 条快速会话候选投影（与部分工作区时间交错以验证排序）。
     *
     * @param base 基准时间
     * @return 快速会话候选列表
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private List<QuickMonitorCandidate> quickRows(Instant base) {
        List<QuickMonitorCandidate> rows = new ArrayList<>(16);
        for (int i = 0; i < 16; i++) {
            rows.add(new QuickMonitorCandidate(
                    TestIds.id(300 + i), "q-" + i, "rt-q-" + i, base.minusSeconds(i * 2L + 1), base));
        }
        return rows;
    }

/**
     * loadRecent 按有界 PageRequest 查询非空来源并跳过空来源查询。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void loadRecentQueriesOnlyNonEmptySourcesWithBoundedLimit() {
        SessionBindingRepository bindingRepo = org.mockito.Mockito.mock(SessionBindingRepository.class);
        ConversationSessionRepository sessionRepo = org.mockito.Mockito.mock(ConversationSessionRepository.class);
        SessionMonitorCandidateLoader loader = new SessionMonitorCandidateLoader(bindingRepo, sessionRepo);
        SessionMonitorCandidateQuery query = new SessionMonitorCandidateQuery("platform-x", TestIds.id(1L), false);
        UUID wsUuid = TestIds.id(501L);
        UUID quickUuid = TestIds.id(601L);
        Instant base = Instant.parse("2026-12-26T12:00:00Z");

        List<SessionMonitorCandidate> empty = loader.loadRecent(query, List.of(), List.of());
        assertThat(empty).isEmpty();
        verify(bindingRepo, org.mockito.Mockito.never()).findMonitorCandidatesByWorkspaceIds(
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());

        when(bindingRepo.findMonitorCandidatesByWorkspaceIds(
                eq(query), eq(List.of(wsUuid)), eq(PageRequest.of(0, 10))))
                .thenReturn(List.of(new WorkspaceMonitorCandidate(wsUuid, TestIds.id(502L), "ws", "rt-w", base)));
        when(sessionRepo.findMonitorCandidatesBySessionIds(
                eq(query), eq(List.of(quickUuid)), eq(PageRequest.of(0, 10))))
                .thenReturn(List.of(new QuickMonitorCandidate(quickUuid, "q", "rt-q", base, base)));

        List<SessionMonitorCandidate> rows = loader.loadRecent(query, List.of(wsUuid), List.of(quickUuid));

        assertThat(rows).hasSize(2);
        verify(bindingRepo).findMonitorCandidatesByWorkspaceIds(eq(query), eq(List.of(wsUuid)), eq(PageRequest.of(0, 10)));
        verify(sessionRepo).findMonitorCandidatesBySessionIds(eq(query), eq(List.of(quickUuid)), eq(PageRequest.of(0, 10)));
    }
}
