package com.nexumcraft.platform.session.monitor;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 基于 Java HttpClient 非阻塞事件循环的 Runtime Session state 网关。
 * 使用专用信号量限制并发在途请求，并配置连接、请求读取与整体调用三重超时。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
@Service
public class HttpSessionMonitorStateGateway implements SessionMonitorStateGateway {
    private static final Logger LOG = LoggerFactory.getLogger(HttpSessionMonitorStateGateway.class);
    private static final String SESSION_PATH_PREFIX = "/api/nexum/session/";
    private static final String STATE_SUFFIX = "/state";
    private static final String AUTH_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";
    private static final int MAX_CAUSE_UNWRAP_DEPTH = 8;

    private final HttpClient httpClient;
    private final String baseUrl;
    private final String runtimeToken;
    private final SessionMonitorGatewayConfig config;
    private final Semaphore bulkhead;
    private final RuntimeMonitorStateParser parser;

    /**
     * Spring 生产注入构造器：创建带连接超时边界的共享非阻塞 HttpClient。
     *
     * @param objectMapper JSON 解析器
     * @param runtimeUrl Runtime 基础地址配置
     * @param runtimeToken Runtime 服务端令牌配置
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Autowired
    public HttpSessionMonitorStateGateway(
            ObjectMapper objectMapper,
            @Value("${nexum.bridge.url:http://127.0.0.1:4317}") String runtimeUrl,
            @Value("${nexum.bridge.token:}") String runtimeToken) {
        this(objectMapper, defaultHttpClient(), new SessionMonitorGatewayConfig(
                runtimeUrl, runtimeToken, Duration.ofMillis(SessionMonitorConstants.REQUEST_TIMEOUT_MS),
                Duration.ofMillis(SessionMonitorConstants.OVERALL_CALL_TIMEOUT_MS),
                SessionMonitorConstants.MAX_CONCURRENT_RUNTIME_CALLS,
                SessionMonitorConstants.SLOW_CALL_THRESHOLD_MS));
    }

    /**
     * 可注入 HttpClient 的测试/定制构造器。
     *
     * @param objectMapper JSON 解析器
     * @param httpClient 非阻塞 HttpClient 实例
     * @param config 网关配置对象
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public HttpSessionMonitorStateGateway(
            ObjectMapper objectMapper, HttpClient httpClient, SessionMonitorGatewayConfig config) {
        this.httpClient = httpClient;
        this.config = config;
        this.parser = new RuntimeMonitorStateParser(objectMapper);
        this.baseUrl = stripTrailingSlash(config.baseUrl());
        this.runtimeToken = config.token() == null ? "" : config.token().trim();
        this.bulkhead = new Semaphore(config.maxConcurrentCalls());
    }

    /**
     * 异步读取会话状态：信号量许可拒绝时立即失败完成，调用方走快照降级而不排队。
     *
     * @param runtimeSessionId Runtime 会话标识
     * @return 快照 future
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Override
    public CompletableFuture<RuntimeMonitorSnapshot> fetchState(String runtimeSessionId) {
        long startMs = System.currentTimeMillis();
        Map<String, String> mdcSnapshot = MdcContextSupport.capture();
        if (!bulkhead.tryAcquire()) {
            // 下游并发额度耗尽时不排队，立即触发本项缓存/跳过降级。
            return CompletableFuture.failedFuture(new RuntimeMonitorFetchException(
                    "bulkhead exhausted", new RejectedExecutionException("bulkhead full"), false));
        }
        try {
            HttpRequest request = buildRequest(runtimeSessionId);
            LOG.debug("[会话监控] 状态查询开始 method=GET target={} startTime={}",
                    safeTargetPath(runtimeSessionId), startMs);
            return dispatch(request, runtimeSessionId, startMs, mdcSnapshot);
        } catch (IllegalArgumentException exception) {
            // 构建非法 URI 等同步失败也必须归还信号量许可。
            bulkhead.release();
            return CompletableFuture.failedFuture(
                    new RuntimeMonitorFetchException("invalid runtime session id", exception, false));
        }
    }

    /**
     * 派发非阻塞 HTTP 请求并挂载整体超时、信号量释放与结果映射。
     *
     * @param request 已构建请求
     * @param runtimeSessionId Runtime 会话标识
     * @param startMs 开始毫秒时间戳
     * @param mdcSnapshot MDC 快照
     * @return 解析后的快照 future
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private CompletableFuture<RuntimeMonitorSnapshot> dispatch(
            HttpRequest request, String runtimeSessionId, long startMs, Map<String, String> mdcSnapshot) {
        CompletableFuture<HttpResponse<String>> raw = httpClient.sendAsync(
                request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        CompletableFuture<HttpResponse<String>> timed = raw.orTimeout(
                config.overallTimeout().toMillis(), TimeUnit.MILLISECONDS);
        CompletableFuture<RuntimeMonitorSnapshot> result = new CompletableFuture<>();
        timed.whenComplete((response, error) -> {
            MdcContextSupport.run(mdcSnapshot, () -> onHttpComplete(runtimeSessionId, startMs, response, error));
            completeResult(result, response, error);
        });
        return result;
    }

    /**
     * HTTP 完成时释放并发许可并记录正常 DEBUG 或慢调用 WARN（不在每个失败回调刷 WARN）。
     *
     * @param runtimeSessionId Runtime 会话标识
     * @param startMs 开始时间戳
     * @param response 响应对象
     * @param error 异步错误（失败汇总 WARN 由聚合层统一单次输出）
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private void onHttpComplete(
            String runtimeSessionId, long startMs, HttpResponse<String> response, Throwable error) {
        bulkhead.release();
        long durationMs = System.currentTimeMillis() - startMs;
        if (error != null || response == null) {
            return;
        }
        if (durationMs >= config.slowCallThresholdMs()) {
            LOG.warn("[会话监控] Runtime 状态慢响应 method=GET target={} status={} durationMs={}",
                    safeTargetPath(runtimeSessionId), response.statusCode(), durationMs);
        } else if (LOG.isDebugEnabled()) {
            LOG.debug("[会话监控] Runtime 状态返回 method=GET target={} status={} durationMs={}",
                    safeTargetPath(runtimeSessionId), response.statusCode(), durationMs);
        }
    }

    /**
     * 把非阻塞 HTTP 结果映射为成功或携带分类异常的失败 future。
     *
     * @param response HTTP 响应
     * @param error 完成异常（可能为 CompletionException 包装）
     * @return 非嵌套的映射 future
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private void completeResult(
            CompletableFuture<RuntimeMonitorSnapshot> result,
            HttpResponse<String> response, Throwable error) {
        if (error != null) {
            // completeExceptionally 直接保存原始分类异常，不经过 thenCompose 的二次包装。
            result.completeExceptionally(toFetchException(error));
            return;
        }
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            IOException cause = new IOException("HTTP status " + response.statusCode());
            result.completeExceptionally(new RuntimeMonitorFetchException("runtime state non-2xx", cause, false));
            return;
        }
        try {
            result.complete(parser.parse(response.body()));
        } catch (IOException exception) {
            result.completeExceptionally(
                    new RuntimeMonitorFetchException("runtime state invalid json", exception, false));
        }
    }

    /**
     * 把异步异常包装为带超时分类的领域异常。
     *
     * @param error 异步完成异常
     * @return 分类后的领域异常
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private RuntimeMonitorFetchException toFetchException(Throwable error) {
        Throwable root = unwrapAsyncError(error);
        return new RuntimeMonitorFetchException("runtime state request failed", root, containsTimeoutCause(root));
    }

    /**
     * 识别 java.util.concurrent.TimeoutException 与 JDK HttpClient 的 HttpTimeoutException 家族。
     *
     * @param error 根异常或上层包装异常
     * @return 超时异常链返回 true
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private boolean containsTimeoutCause(Throwable error) {
        Throwable current = error;
        int depth = 0;
        while (current != null && depth < MAX_CAUSE_UNWRAP_DEPTH) {
            if (current instanceof TimeoutException || current instanceof HttpTimeoutException) {
                return true;
            }
            current = current.getCause();
            depth++;
        }
        return false;
    }

    /**
     * 构建受保护的 GET /state 请求（令牌仅写入下游请求头）。
     *
     * @param runtimeSessionId Runtime 会话标识
     * @return HttpRequest
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private HttpRequest buildRequest(String runtimeSessionId) {
        String encoded = URLEncoder.encode(runtimeSessionId, StandardCharsets.UTF_8);
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + SESSION_PATH_PREFIX + encoded + STATE_SUFFIX))
                .timeout(config.requestTimeout())
                .header("Accept", "application/json")
                .GET();
        if (!runtimeToken.isEmpty()) {
            builder.header(AUTH_HEADER, BEARER_PREFIX + runtimeToken);
        }
        return builder.build();
    }

    /**
     * 构建默认非阻塞 HttpClient 并设置连接超时。
     *
     * @return HttpClient 实例
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private static HttpClient defaultHttpClient() {
        return HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(SessionMonitorConstants.CONNECT_TIMEOUT_MS))
                .build();
    }

    /**
     * 去除基础地址末尾斜杠避免双斜杠路径。
     *
     * @param value 原始基础地址
     * @return 规范化地址
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private static String stripTrailingSlash(String value) {
        String normalized = value == null ? "" : value.trim();
        return normalized.endsWith("/") ? normalized.substring(0, normalized.length() - 1) : normalized;
    }

    /**
     * 返回不包含查询参数的日志安全目标路径。
     *
     * @param runtimeSessionId Runtime 会话标识
     * @return 日志安全目标路径
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private String safeTargetPath(String runtimeSessionId) {
        return SESSION_PATH_PREFIX + runtimeSessionId + STATE_SUFFIX;
    }

    /**
     * 剥离异步包装异常层以保留真实根异常（最多 8 层防循环引用）。
     *
     * @param error 原始异步异常
     * @return 根异常对象
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private Throwable unwrapAsyncError(Throwable error) {
        Throwable current = error;
        int depth = 0;
        while (depth < MAX_CAUSE_UNWRAP_DEPTH && isWrapperException(current) && current.getCause() != null) {
            current = current.getCause();
            depth++;
        }
        return current;
    }

    /**
     * 判断是否为异步包装异常类型。
     *
     * @param value 当前异常对象
     * @return 是包装异常时返回 true
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private boolean isWrapperException(Throwable value) {
        return value instanceof CompletionException || value instanceof ExecutionException;
    }
}
