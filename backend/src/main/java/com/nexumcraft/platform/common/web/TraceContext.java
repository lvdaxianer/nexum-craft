package com.nexumcraft.platform.common.web;

import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.MDC;

/**
 * 管理 HTTP 请求 traceId 的格式校验和 MDC 生命周期。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public final class TraceContext {
    /** traceId 请求头和 MDC 键。 */
    public static final String TRACE_ID_KEY = "traceId";
    /** traceId HTTP 请求头。 */
    public static final String TRACE_ID_HEADER = "X-Trace-Id";

    private static final int MAX_TRACE_ID_LENGTH = 64;
    private static final int TRACE_ID_SUFFIX_MAX_LENGTH = MAX_TRACE_ID_LENGTH - 1;
    private static final Pattern TRACE_ID_PATTERN = Pattern.compile(
            "[A-Za-z0-9][A-Za-z0-9._-]{0," + TRACE_ID_SUFFIX_MAX_LENGTH + "}");

    private TraceContext() {
    }

    /**
     * 校验上游 traceId 是否符合长度和字符边界。
     *
     * @param candidate 上游 traceId
     * @return 是否合法
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public static boolean isValid(String candidate) {
        return candidate != null
                && candidate.length() <= MAX_TRACE_ID_LENGTH
                && TRACE_ID_PATTERN.matcher(candidate).matches();
    }

    /**
     * 复用合法 traceId，否则生成新的高熵标识。
     *
     * @param candidate 上游 traceId
     * @return 本次请求 traceId
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public static String resolve(String candidate) {
        return isValid(candidate) ? candidate : newTraceId();
    }

    /**
     * 返回当前线程的 traceId。
     *
     * @return 当前 traceId，未建立上下文时为空
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public static Optional<String> current() {
        return Optional.ofNullable(MDC.get(TRACE_ID_KEY));
    }

    /**
     * 将 traceId 写入当前线程上下文。
     *
     * @param traceId 本次请求 traceId
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public static void bind(String traceId) {
        MDC.put(TRACE_ID_KEY, traceId);
    }

    /**
     * 清理当前线程的 traceId，避免线程复用导致上下文串线。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public static void clear() {
        MDC.remove(TRACE_ID_KEY);
    }

    /**
     * 生成无分隔符的 UUID traceId。
     *
     * @return 新 traceId
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private static String newTraceId() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
