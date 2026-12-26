package com.nexumcraft.platform.session.monitor;

import java.util.Map;
import java.util.function.Supplier;
import org.slf4j.MDC;

/**
 * 异步回调的 MDC 快照恢复与现场清理工具，防止 HttpClient 事件循环或完成线程串用 traceId。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
public final class MdcContextSupport {
    /**
     * 工具类禁止实例化。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private MdcContextSupport() {
    }

    /**
     * 捕获当前线程 MDC 快照供异步线程提交时使用。
     *
     * @return MDC 上下文副本（可能为 null）
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public static Map<String, String> capture() {
        return MDC.getCopyOfContextMap();
    }

    /**
     * 在指定 MDC 快照下执行无返回值动作，结束后恢复线程原有上下文。
     *
     * @param snapshot 提交时捕获的 MDC 快照
     * @param action 需要执行的动作
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public static void run(Map<String, String> snapshot, Runnable action) {
        Map<String, String> previous = MDC.getCopyOfContextMap();
        try {
            apply(snapshot);
            action.run();
        } finally {
            apply(previous);
        }
    }

    /**
     * 在指定 MDC 快照下执行有返回值调用，结束后恢复线程原有上下文。
     *
     * @param snapshot 提交时捕获的 MDC 快照
     * @param supplier 需要执行的调用
     * @param <T> 返回值类型
     * @return 调用结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public static <T> T call(Map<String, String> snapshot, Supplier<T> supplier) {
        Map<String, String> previous = MDC.getCopyOfContextMap();
        try {
            apply(snapshot);
            return supplier.get();
        } finally {
            apply(previous);
        }
    }

    /**
     * 应用或清空 MDC 上下文。
     *
     * @param context 目标上下文
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private static void apply(Map<String, String> context) {
        if (context == null || context.isEmpty()) {
            // 空上下文必须清空，避免残留上一个任务的 traceId。
            MDC.clear();
        } else {
            // 非空上下文按快照恢复，保证子任务日志带原始 traceId。
            MDC.setContextMap(context);
        }
    }
}
