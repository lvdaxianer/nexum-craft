package com.nexumcraft.platform.common.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 统一记录 HTTP 请求入口和出口摘要，不记录请求体、令牌或密码。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class RequestAuditFilter extends OncePerRequestFilter {
    private static final Logger LOG = LoggerFactory.getLogger(RequestAuditFilter.class);
    private static final int MAX_PATH_LENGTH = 256;

    /**
     * 记录一次请求的受控入口和出口信息。
     *
     * @param request HTTP 请求
     * @param response HTTP 响应
     * @param filterChain 过滤器链
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     * @throws ServletException 过滤器链处理失败
     * @throws IOException 过滤器链读写失败
     */
    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        long startedAt = System.nanoTime();
        String method = request.getMethod();
        String path = boundedPath(request.getRequestURI());
        LOG.info("[HTTP请求] request started method={} path={}", method, path);
        try {
            filterChain.doFilter(request, response);
        } finally {
            long durationMs = elapsedMillis(startedAt);
            LOG.info("[HTTP请求] request completed method={} path={} status={} durationMs={}",
                    method, path, response.getStatus(), durationMs);
        }
    }

    /**
     * 限制日志路径长度，避免异常请求制造无界日志。
     *
     * @param path 请求路径
     * @return 有界路径
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private String boundedPath(String path) {
        return path == null ? "" : path.substring(0, Math.min(path.length(), MAX_PATH_LENGTH));
    }

    /**
     * 计算请求耗时毫秒数。
     *
     * @param startedAt 纳秒起始时间
     * @return 耗时毫秒
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private long elapsedMillis(long startedAt) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
    }
}
