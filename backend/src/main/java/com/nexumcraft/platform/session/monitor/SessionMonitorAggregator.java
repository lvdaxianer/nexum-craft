package com.nexumcraft.platform.session.monitor;

import com.nexumcraft.platform.session.web.SessionMonitorItemResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 有界并发批量聚合 Runtime 状态：非阻塞异步任务 + 信号量网关并发上限 + 汇总单次降级日志。
 * 不在聚合流程中执行任何数据库查询。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
@Component
public class SessionMonitorAggregator {
    private final SessionMonitorStateGateway gateway;
    private final SessionMonitorCache cache;

    /**
     * 注入状态网关与快照缓存。
     *
     * @param gateway Runtime 状态非阻塞网关
     * @param cache 页面与最近目标快照缓存
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public SessionMonitorAggregator(SessionMonitorStateGateway gateway, SessionMonitorCache cache) {
        this.gateway = gateway;
        this.cache = cache;
    }

    /**
     * 并发拉取候选状态并在全部完成后按优先级排序输出可展示项。
     *
     * @param candidates 有界候选列表
     * @return 完成时包含排序后全部可展示项的 future
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public CompletableFuture<List<SessionMonitorItemResponse>> aggregate(List<SessionMonitorCandidate> candidates) {
        AggregationBatch batch = new AggregationBatch(candidates, cache, gateway);
        return batch.start();
    }

    /**
     * 单次聚合批次的可变结果收集上下文（仅内存并发 Map，无远程调用阻塞）。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private static final class AggregationBatch {
        private static final Logger LOG = LoggerFactory.getLogger(SessionMonitorAggregator.class);
        private static final float MAP_LOAD_FACTOR = 0.75f;
        private static final int MAX_UNWRAP_DEPTH = 8;

        private final List<SessionMonitorCandidate> candidates;
        private final SessionMonitorCache cache;
        private final SessionMonitorStateGateway gateway;
        private final Map<String, CandidateOutcome> outcomes;
        private final AtomicReference<Throwable> firstFailure = new AtomicReference<>();
        private final Map<String, String> mdcSnapshot;
        private final long startedAtMs = System.currentTimeMillis();

        /**
         * 初始化批次结果容器与日志上下文快照。
         *
         * @param candidates 候选列表
         * @param cache 快照缓存
         * @param gateway 状态网关
         * @author lvdaxianer@yeah.net
         * @date 2026-12-26
         */
        AggregationBatch(List<SessionMonitorCandidate> candidates,
                         SessionMonitorCache cache, SessionMonitorStateGateway gateway) {
            this.candidates = List.copyOf(candidates);
            this.cache = cache;
            this.gateway = gateway;
            this.outcomes = new ConcurrentHashMap<>(
                    (int) (Math.max(1, this.candidates.size()) / MAP_LOAD_FACTOR) + 1);
            this.mdcSnapshot = MdcContextSupport.capture();
        }

        /**
         * 启动所有异步追踪任务并在 allOf 完成后合并排序。
         *
         * @return 排序后的监控响应项列表 future
         * @author lvdaxianer@yeah.net
         * @date 2026-12-26
         */
        CompletableFuture<List<SessionMonitorItemResponse>> start() {
            List<CompletableFuture<Void>> tasks = candidates.stream().map(this::track).toList();
            return CompletableFuture.allOf(tasks.toArray(CompletableFuture[]::new))
                    .thenApply(ignored -> MdcContextSupport.call(mdcSnapshot, this::collectSortedItems));
        }

        /**
         * 为单个候选挂接异步结果处理与记录（同步异常也转为失败 future 而不打断批次提交）。
         *
         * @param candidate 会话候选
         * @return 完成时结果已写入 outcomes 的 Void future
         * @author lvdaxianer@yeah.net
         * @date 2026-12-26
         */
        private CompletableFuture<Void> track(SessionMonitorCandidate candidate) {
            return fetchSafely(candidate)
                    .handle((snapshot, error) -> snapshot != null && error == null
                            ? CandidateOutcome.success(candidate, snapshot)
                            : CandidateOutcome.failure(candidate, isTimeoutCause(error), unwrapCause(error)))
                    .thenAccept(this::recordOutcome);
        }

        /**
         * 安全调用网关捕获同步 RuntimeException 以免流式 map 阶段中断。
         *
         * @param candidate 会话候选
         * @return 网关 future
         * @author lvdaxianer@yeah.net
         * @date 2026-12-26
         */
        private CompletableFuture<RuntimeMonitorSnapshot> fetchSafely(SessionMonitorCandidate candidate) {
            try {
                return gateway.fetchState(candidate.runtimeSessionId());
            } catch (RuntimeException exception) {
                return CompletableFuture.failedFuture(exception);
            }
        }

        /**
         * 记录单项结果：成功更新最近快照缓存，失败记录首个根异常供汇总日志保留堆栈。
         *
         * @param outcome 单项结果
         * @author lvdaxianer@yeah.net
         * @date 2026-12-26
         */
        private void recordOutcome(CandidateOutcome outcome) {
            outcomes.put(outcome.candidate().key(), outcome);
            outcome.snapshot().ifPresent(s -> cache.recordSuccess(outcome.candidate().key(), s));
            outcome.error().ifPresent(error -> firstFailure.compareAndSet(null, error));
        }

        /**
         * 合并新鲜项与过期快照降级项并按优先级稳定排序、输出单次汇总降级日志。
         *
         * @return 排序后的监控响应项不可变列表
         * @author lvdaxianer@yeah.net
         * @date 2026-12-26
         */
        private List<SessionMonitorItemResponse> collectSortedItems() {
            List<SessionMonitorItemResponse> items = new ArrayList<>(candidates.size());
            outcomes.values().forEach(outcome -> toItem(outcome).ifPresent(items::add));
            items.sort(SessionMonitorItemMapper.SORT_ORDER);
            logDegradedSummaryIfNeeded();
            return List.copyOf(items);
        }

        /**
         * 将单项结果映射为对外响应项（优先新鲜快照，失败时用最近快照并标 stale）。
         *
         * @param outcome 单项聚合结果
         * @return 可展示的响应项或空 Optional
         * @author lvdaxianer@yeah.net
         * @date 2026-12-26
         */
        private Optional<SessionMonitorItemResponse> toItem(CandidateOutcome outcome) {
            Optional<SessionMonitorItemResponse> fresh = outcome.snapshot()
                    .flatMap(s -> SessionMonitorItemMapper.toItem(outcome.candidate(), s, false));
            if (fresh.isPresent()) {
                // 本次拉取成功的快照直接展示。
                return fresh;
            }
            // 拉取失败的项仅在存在历史成功快照时降级展示，避免未知空闲候选挤占活跃名额。
            return cache.lastKnown(outcome.candidate().key())
                    .flatMap(last -> SessionMonitorItemMapper.toItem(outcome.candidate(), last, true));
        }

        /**
         * 批次存在下游失败时只输出一条带首个堆栈的 WARN 汇总，避免逐会话循环刷日志。
         *
         * @author lvdaxianer@yeah.net
         * @date 2026-12-26
         */
        private void logDegradedSummaryIfNeeded() {
            long failed = outcomes.values().stream().filter(o -> o.snapshot().isEmpty()).count();
            if (failed == 0L) {
                return;
            }
            long timeout = outcomes.values().stream().filter(CandidateOutcome::timeout).count();
            long durationMs = System.currentTimeMillis() - startedAtMs;
            LOG.warn("[会话监控] 下游状态部分降级 total={} failed={} timeout={} durationMs={}",
                    candidates.size(), failed, timeout, durationMs, firstFailure.get());
        }

        /**
         * 判断异常链中是否包含超时原因。
         *
         * @param error 原始异步异常
         * @return 包含 TimeoutException 或超时标记时返回 true
         * @author lvdaxianer@yeah.net
         * @date 2026-12-26
         */
        private static boolean isTimeoutCause(Throwable error) {
            Throwable current = unwrapCause(error);
            if (current instanceof RuntimeMonitorFetchException fetchException) {
                return fetchException.isTimeout();
            }
            return current instanceof java.util.concurrent.TimeoutException;
        }

        /**
         * 剥离 CompletionException/ExecutionException 包装层（最多 8 层）。
         *
         * @param error 异常对象
         * @return 非空根异常（入参为空时给兜底 IllegalStateException）
         * @author lvdaxianer@yeah.net
         * @date 2026-12-26
         */
        private static Throwable unwrapCause(Throwable error) {
            Throwable current = error != null ? error : new IllegalStateException("unknown downstream error");
            int depth = 0;
            while (depth < MAX_UNWRAP_DEPTH
                    && (current instanceof CompletionException || current instanceof ExecutionException)
                    && current.getCause() != null) {
                current = current.getCause();
                depth++;
            }
            return current;
        }
    }

    /**
     * 单项聚合结果容器（Optional 字段消除空引用）。
     *
     * @param candidate 来源候选
     * @param snapshot 新鲜快照（失败时为空 Optional）
     * @param timeout 是否超时失败
     * @param error 失败根异常（成功时为空 Optional）
     */
    private record CandidateOutcome(
            SessionMonitorCandidate candidate,
            Optional<RuntimeMonitorSnapshot> snapshot,
            boolean timeout,
            Optional<Throwable> error) {
        /**
         * 构造成功结果。
         *
         * @param candidate 会话候选
         * @param snapshot 新鲜快照
         * @return 成功结果记录
         * @author lvdaxianer@yeah.net
         * @date 2026-12-26
         */
        static CandidateOutcome success(SessionMonitorCandidate candidate, RuntimeMonitorSnapshot snapshot) {
            return new CandidateOutcome(candidate, Optional.of(snapshot), false, Optional.empty());
        }

        /**
         * 构造失败结果。
         *
         * @param candidate 会话候选
         * @param timeout 是否超时
         * @param error 失败根异常
         * @return 失败结果记录
         * @author lvdaxianer@yeah.net
         * @date 2026-12-26
         */
        static CandidateOutcome failure(SessionMonitorCandidate candidate, boolean timeout, Throwable error) {
            return new CandidateOutcome(candidate, Optional.empty(), timeout, Optional.of(error));
        }
    }
}
