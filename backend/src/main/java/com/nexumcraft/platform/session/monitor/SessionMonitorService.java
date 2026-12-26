package com.nexumcraft.platform.session.monitor;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.project.service.ProjectException;
import com.nexumcraft.platform.session.web.SessionMonitorItemResponse;
import com.nexumcraft.platform.session.web.SessionMonitorPageResponse;
import java.util.List;
import java.util.Optional;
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
     * 查询当前主体可见的两来源监控分页结果（默认最多 10 条）。
     * 数据库只读事务在 loader 内提交完毕后才开始 Runtime HTTP 读取，避免长事务或持有连接等待下游。
     *
     * @param actor 当前已认证主体
     * @param page 页码（0 起始）
     * @param size 每页条数（1–10）
     * @return 监控分页响应（下游故障时降级为空页或缓存页，不返回 null）
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public SessionMonitorPageResponse list(AuthenticatedUser actor, int page, int size) {
        validateBounds(page, size);
        SessionMonitorQuerySpec spec = new SessionMonitorQuerySpec(
                actor.platformId(), actor.id(), actor.isPlatformAdmin(), page, size);
        Optional<SessionMonitorPageResponse> cached = cache.findPage(spec);
        if (cached.isPresent()) {
            // 命中短 TTL 缓存直接返回，不重复访问数据库或 Runtime。
            return cached.get();
        }
        List<SessionMonitorCandidate> candidates = loader.load(toCandidateQuery(spec));
        return loadWithFallback(candidates, spec);
    }

    /**
     * 通过单飞与有界超时执行聚合，超时或异常时复用页面缓存或返回空页。
     *
     * @param candidates 已加载候选列表
     * @param spec 页面范围键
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
     * 构建聚合异步 future 并在完成后切片当前分页。
     *
     * @param candidates 候选列表
     * @param spec 页面范围键
     * @return 分页响应 future
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private java.util.concurrent.CompletableFuture<SessionMonitorPageResponse> loadPage(
            List<SessionMonitorCandidate> candidates, SessionMonitorQuerySpec spec) {
        return aggregator.aggregate(candidates).thenApply(sorted -> slicePage(sorted, spec));
    }

    /**
     * 在有序完整列表上按页码安全切片（long 防溢出）。
     *
     * @param sorted 已排序列表
     * @param spec 页码与大小
     * @return 当前页响应与 hasNext 标志
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private SessionMonitorPageResponse slicePage(
            List<SessionMonitorItemResponse> sorted, SessionMonitorQuerySpec spec) {
        long fromLong = (long) spec.page() * spec.size();
        if (fromLong >= sorted.size()) {
            // 页码超出候选范围时返回空页且 hasNext=false。
            return emptyPage(spec);
        }
        int from = (int) fromLong;
        int to = (int) Math.min(fromLong + spec.size(), sorted.size());
        return new SessionMonitorPageResponse(
                List.copyOf(sorted.subList(from, to)), spec.page(), spec.size(), to < sorted.size());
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
     * @return 空 items 的页面对象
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
        if (page < SessionMonitorConstants.DEFAULT_PAGE || size < 1 || size > SessionMonitorConstants.MAX_SIZE) {
            throw new ProjectException(ApiErrorCode.VALIDATION_ERROR);
        }
    }
}
