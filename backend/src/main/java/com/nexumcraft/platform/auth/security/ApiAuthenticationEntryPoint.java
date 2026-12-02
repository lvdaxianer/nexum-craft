package com.nexumcraft.platform.auth.security;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/**
 * 处理受保护 API 缺少认证信息的统一入口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Component
public class ApiAuthenticationEntryPoint implements AuthenticationEntryPoint {
    private static final Logger LOG = LoggerFactory.getLogger(ApiAuthenticationEntryPoint.class);
    private final SecurityErrorResponseWriter responseWriter;

    /**
     * 创建认证失败入口。
     *
     * @param responseWriter 安全错误响应写入器
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public ApiAuthenticationEntryPoint(SecurityErrorResponseWriter responseWriter) {
        this.responseWriter = responseWriter;
    }

    /**
     * 返回统一未认证响应。
     *
     * @param request HTTP 请求
     * @param response HTTP 响应
     * @param exception Spring Security 认证异常
     * @throws IOException 响应写入失败
     * @throws ServletException Servlet 处理失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception) throws IOException, ServletException {
        LOG.warn("[认证拒绝] protected API requires authentication");
        responseWriter.write(response, ApiErrorCode.UNAUTHORIZED);
    }
}
