package com.nexumcraft.platform.common.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 在 HTTP 请求边界建立、传播并清理 traceId。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {
    /**
     * 建立请求上下文并把 traceId 返回给调用方。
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
        String traceId = TraceContext.resolve(request.getHeader(TraceContext.TRACE_ID_HEADER));
        TraceContext.bind(traceId);
        response.setHeader(TraceContext.TRACE_ID_HEADER, traceId);
        try {
            filterChain.doFilter(request, response);
        } finally {
            TraceContext.clear();
        }
    }
}
