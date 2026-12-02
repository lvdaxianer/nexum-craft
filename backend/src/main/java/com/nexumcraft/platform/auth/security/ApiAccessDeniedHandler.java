package com.nexumcraft.platform.auth.security;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/**
 * 处理已认证用户无权限访问受保护 API 的统一入口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Component
public class ApiAccessDeniedHandler implements AccessDeniedHandler {
    private static final Logger LOG = LoggerFactory.getLogger(ApiAccessDeniedHandler.class);
    private final SecurityErrorResponseWriter responseWriter;

    /**
     * 创建无权限处理器。
     *
     * @param responseWriter 安全错误响应写入器
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public ApiAccessDeniedHandler(SecurityErrorResponseWriter responseWriter) {
        this.responseWriter = responseWriter;
    }

    /**
     * 返回统一无权限响应。
     *
     * @param request HTTP 请求
     * @param response HTTP 响应
     * @param exception Spring Security 权限异常
     * @throws IOException 响应写入失败
     * @throws ServletException Servlet 处理失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException exception) throws IOException, ServletException {
        LOG.warn("[授权拒绝] authenticated user lacks required permission");
        responseWriter.write(response, ApiErrorCode.FORBIDDEN);
    }
}
