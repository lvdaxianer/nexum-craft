package com.nexumcraft.platform.session.monitor;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.project.service.ProjectException;
import com.nexumcraft.platform.session.web.SessionMonitorItemResponse;
import com.nexumcraft.platform.session.web.SessionMonitorPageResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 会话监控聚合查询应用服务：协调候选只读加载、页面缓存单飞、有界等待与对外分页切片。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
@Service
public class SessionMonitorService {
    private static final Logger LOG = LoggerFactory.getLogger(SessionMonitorService.class);
    private static final float MAP_LOAD_FACTOR = 0.75f;
    private static final int MIN_MAP_CAPACITY = 16;

    private final SessionMonitorCandidateLoader loader;
    private final SessionMonitorAggregator aggregator;
    private final SessionMonitorCache cache;

    /**
     * 注入候选加载器、异步聚合器与缓存。
     *
     * @param loader 候选批量只读加载器
     * @param aggregator Runtime 状态并发聚合器
     * @param cache 监控缓存
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public SessionMonitorService(
            SessionMonitorCandidateLoader loader,
            SessionMonitorAggregator aggregator,
            SessionMonitorCache cache) {
        this.loader = loader;
        this.aggregator = aggregator;
        this.cache = cache;
    }

    /**
     * 查询当前主体可见的两来源监控分页结果（默认最多 10 条，不带最近目标列表）。
     *
     * @param actor 当前已认证主体
     * @param page 页码（0 起始）
     * @param size 每页条数（1–10）
     * @return 监控分页响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public SessionMonitorPageResponse list(AuthenticatedUser actor, int page, int size) {
        return list(actor, page, size, List.of());
    }

    /**
     * 查询监控分页结果并附带按 recentKeys 顺序排列的最近目标监控项；基础与最近候选去重后只聚合一次。
     * 数据库只读事务在 loader 内提交完毕后才开始 Runtime HTTP 读取，避免长事务或持有连接等待下游。
     *
     * @param actor 当前已认证主体
     * @param page 页码（0 起始）
     * @param size 每页条数（1–10）
     * @param recentKeys 可选最近目标键列表（原始数量不得超过 RECENT_KEYS_MAX）
     * @return 监控分页响应（下游故障时降级为缓存页或空页，recentItems 非 null）
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public SessionMonitorPageResponse list(
            AuthenticatedUser actor, int page, int size, List<String> recentKeys) {
        validateBounds(page, size);
        validateRecentKeyBounds(recentKeys);
        List<String> canonicalRecent = SessionMonitorRecentKeyCodec.normalize(recentKeys);
        SessionMonitorQuerySpec spec = new SessionMonitorQuerySpec(
                actor.platformId(), actor.id(), actor.isPlatformAdmin(), page, size, canonicalRecent);
        Optional<SessionMonitorPageResponse> cached = cache.findPage(spec);
        // 命中短 TTL 缓存直接返回，不重复访问数据库或 Runtime。
        if (cached.isPresent()) {
            return cached.get();
        }
        SessionMonitorCandidateQuery filter = toCandidateQuery(spec);
        List<SessionMonitorCandidate> base = loader.load(filter);
        List<SessionMonitorCandidate> merged = mergeCandidates(base, loadRecentCandidates(filter, canonicalRecent));
        return loadWithFallback(merged, spec);
    }

    /**
     * 通过单飞与有界超时执行聚合，超时或异常时复用页面缓存或返回空页。
     *
     * @param candidates 已去重合并的有界候选列表
     * @param spec 页面与最近键范围键
     * @return 聚合或降级后的页面响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private SessionMonitorPageResponse loadWithFallback(
            List<SessionMonitorCandidate> candidates, SessionMonitorQuerySpec spec) {
        try {
            return cache.singleFlight(spec, () -> loadPage(candidates, spec)).get(
                    SessionMonitorConstants.OVERALL_BATCH_TIMEOUT_MS + SessionMonitorConstants.SERVICE_WAIT_BUFFER_MS,
                    TimeUnit.MILLISECONDS);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return fallbackPage(spec, exception);
        } catch (TimeoutException | ExecutionException exception) {
            return fallbackPage(spec, exception);
        }
    }

    /**
     * 构建聚合异步 future 并在完成后切片当前分页并解析最近目标列表。
     *
     * @param candidates 已去重合并候选列表
     * @param spec 页面范围键
     * @return 分页响应 future
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private CompletableFuture<SessionMonitorPageResponse> loadPage(
            List<SessionMonitorCandidate> candidates, SessionMonitorQuerySpec spec) {
        return aggregator.aggregate(candidates).thenApply(sorted -> buildPage(sorted, spec));
    }

    /**
     * 在有序完整列表上按页码安全切片并提取按请求顺序排列的最近目标项。
     *
     * @param sorted 已排序全部聚合结果
     * @param spec 页码、大小与最近键
     * @return 当前页响应与最近目标列表
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private SessionMonitorPageResponse buildPage(
            List<SessionMonitorItemResponse> sorted, SessionMonitorQuerySpec spec) {
        long fromLong = Math.min((long) spec.page() * spec.size(), sorted.size());
        long toLong = Math.min(fromLong + spec.size(), sorted.size());
        List<SessionMonitorItemResponse> pageItems = List.copyOf(sorted.subList((int) fromLong, (int) toLong));
        return new SessionMonitorPageResponse(pageItems, spec.page(), spec.size(), toLong < sorted.size(),
                resolveRecentItems(sorted, spec.recentKeys()));
    }

    /**
     * 按请求的规范最近键顺序从全部聚合结果中映射已命中的监控项。
     *
     * @param sorted 全部聚合监控项
     * @param recentKeys 规范化最近键列表
     * @return 有序且非 null 的最近目标监控项列表
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private List<SessionMonitorItemResponse> resolveRecentItems(
            List<SessionMonitorItemResponse> sorted, List<String> recentKeys) {
        // 未请求最近键时无需构建索引映射
        if (recentKeys.isEmpty()) {
            return List.of();
        }
        int capacity = (int) (Math.max(MIN_MAP_CAPACITY, sorted.size()) / MAP_LOAD_FACTOR) + 1;
        Map<String, SessionMonitorItemResponse> byKey = new LinkedHashMap<>(capacity, MAP_LOAD_FACTOR);
        for (SessionMonitorItemResponse item : sorted) {
            byKey.putIfAbsent(item.key(), item);
        }
        List<SessionMonitorItemResponse> result = new ArrayList<>(recentKeys.size());
        for (String key : recentKeys) {
            SessionMonitorItemResponse item = byKey.get(key);
            // 未解析成功或无权限的键静默跳过，不影响其余命中项
            if (item != null) {
                result.add(item);
            }
        }
        return List.copyOf(result);
    }

    /**
     * 加载非空最近键对应的归属内候选，空最近键时直接返回空列表。
     *
     * @param filter 平台与归属过滤条件
     * @param canonicalRecent 规范化最近键列表
     * @return 最近目标候选列表
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private List<SessionMonitorCandidate> loadRecentCandidates(
            SessionMonitorCandidateQuery filter, List<String> canonicalRecent) {
        // 没有合法最近目标键时无需访问仓储
        if (canonicalRecent.isEmpty()) {
            return List.of();
        }
        return loader.loadRecent(filter, SessionMonitorRecentKeyCodec.workspaceIds(canonicalRecent),
                SessionMonitorRecentKeyCodec.quickIds(canonicalRecent));
    }

    /**
     * 按稳定键合并两批候选（基础候选优先保留）以消除同一 Runtime 会话的重复聚合。
     *
     * @param base 基础候选列表
     * @param recent 最近目标候选列表
     * @return 按首次出现顺序去重后的候选列表
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private List<SessionMonitorCandidate> mergeCandidates(
            List<SessionMonitorCandidate> base, List<SessionMonitorCandidate> recent) {
        int total = base.size() + recent.size();
        Map<String, SessionMonitorCandidate> byKey = new LinkedHashMap<>(
                (int) (Math.max(MIN_MAP_CAPACITY, total) / MAP_LOAD_FACTOR) + 1, MAP_LOAD_FACTOR);
        for (SessionMonitorCandidate candidate : base) {
            byKey.putIfAbsent(candidate.key(), candidate);
        }
        for (SessionMonitorCandidate candidate : recent) {
            byKey.putIfAbsent(candidate.key(), candidate);
        }
        return List.copyOf(byKey.values());
    }

    /**
     * 聚合异常时读取已有页面缓存并打印一次安全 WARN（带原始异常堆栈）。
     *
     * @param spec 查询键
     * @param cause 触发降级的异常
     * @return 缓存页面或空页
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private SessionMonitorPageResponse fallbackPage(SessionMonitorQuerySpec spec, Throwable cause) {
        LOG.warn("[会话监控] 聚合等待降级使用缓存 page={} size={} platformId={}",
                spec.page(), spec.size(), spec.platformId(), cause);
        return cache.findPage(spec).orElseGet(() -> emptyPage(spec));
    }

    /**
     * 构建空页响应。
     *
     * @param spec 查询键
     * @return 空 items 与空 recentItems 的页面对象
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private SessionMonitorPageResponse emptyPage(SessionMonitorQuerySpec spec) {
        return new SessionMonitorPageResponse(List.of(), spec.page(), spec.size(), false);
    }

    /**
     * 将缓存规格转换为仓储查询参数。
     *
     * @param spec 缓存规格
     * @return 仓储查询参数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private SessionMonitorCandidateQuery toCandidateQuery(SessionMonitorQuerySpec spec) {
        return new SessionMonitorCandidateQuery(spec.platformId(), spec.actorId(), spec.platformWide());
    }

    /**
     * 防御性校验分页参数边界（与 Controller Bean Validation 双重保护）。
     *
     * @param page 页码
     * @param size 每页条数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private void validateBounds(int page, int size) {
        // 分页参数越界直接抛出参数校验异常
        if (page < SessionMonitorConstants.DEFAULT_PAGE || size < 1 || size > SessionMonitorConstants.MAX_SIZE) {
            throw new ProjectException(ApiErrorCode.VALIDATION_ERROR);
        }
    }

    /**
     * 校验原始 recentKeys 列表数量上限，超过 10 个立即拒绝而不进入聚合。
     *
     * @param recentKeys 原始请求 recentKeys 列表（可空）
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private void validateRecentKeyBounds(List<String> recentKeys) {
        // 原始传入键数量超限时在访问任何存储前快速失败
        if (recentKeys != null && recentKeys.size() > SessionMonitorConstants.RECENT_KEYS_MAX) {
            throw new ProjectException(ApiErrorCode.VALIDATION_ERROR);
        }
    }
}
