package com.nexumcraft.platform.auth.security;

import com.nexumcraft.platform.auth.service.AuthException;
import com.nexumcraft.platform.auth.service.AuthService;
import com.nexumcraft.platform.audit.domain.AuditEvent;
import com.nexumcraft.platform.audit.domain.AuditType;
import com.nexumcraft.platform.audit.service.AuditLogWriter;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.common.web.TraceContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 使用服务端可撤销会话建立无状态 Bearer SecurityContext。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Component
public class SessionBearerAuthenticationFilter extends OncePerRequestFilter {
    private static final String NEXUM_INTERNAL_PREFIX = "/api/internal/nexum/";
    private static final Logger LOG = LoggerFactory
            .getLogger(SessionBearerAuthenticationFilter.class);
    private final AuthService authService;
    private final PlatformProperties platformProperties;
    private final SecurityErrorResponseWriter responseWriter;
    private final AuditLogWriter auditLogWriter;

    /**
     * 创建 Bearer 会话过滤器。
     *
     * @param authService 认证服务
     * @param platformProperties 平台配置
     * @param responseWriter 安全错误响应写入器
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public SessionBearerAuthenticationFilter(
            AuthService authService,
            PlatformProperties platformProperties,
            SecurityErrorResponseWriter responseWriter,
            AuditLogWriter auditLogWriter) {
        this.authService = authService;
        this.platformProperties = platformProperties;
        this.responseWriter = responseWriter;
        this.auditLogWriter = auditLogWriter;
    }

    /**
     * 只处理提供 Authorization 头的请求，缺失凭证交给授权规则处理。
     *
     * @param request HTTP 请求
     * @param response HTTP 响应
     * @param filterChain 过滤器链
     * @throws ServletException 过滤器链处理失败
     * @throws IOException 响应写入失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String authorization = request.getHeader("Authorization");
        if (authorization == null || authorization.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }
        try {
            authenticate(authorization);
            filterChain.doFilter(request, response);
        } catch (AuthException exception) {
            LOG.warn("[认证拒绝] bearer request rejected errorCode={}",
                    exception.getErrorCode().code());
            writeInvalidSessionAudit(request, exception);
            responseWriter.write(response, exception.getErrorCode());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    /**
     * 内部 Runtime 回调使用服务间 Token，由各自 Controller/Service 独立校验，不能按用户会话 Token 处理。
     *
     * @param request HTTP 请求
     * @return 是否跳过用户 Bearer 会话认证
     * @author lvdaxianer@yeah.net
     * @date 2026-12-29
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getRequestURI().startsWith(NEXUM_INTERNAL_PREFIX);
    }

    /**
     * 将认证服务返回的主体转换为 Spring Security 认证对象。
     *
     * @param authorization Authorization 请求头
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private void authenticate(String authorization) {
        AuthenticatedUser user = authService.authenticate(
                authorization, platformProperties.getPlatformId());
        List<SimpleGrantedAuthority> authorities = user.authorities().stream()
                .map(SimpleGrantedAuthority::new)
                .toList();
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(user, null, authorities));
    }

    private void writeInvalidSessionAudit(HttpServletRequest request, AuthException exception) {
        try {
            auditLogWriter.save(platformProperties.getPlatformId(), new AuditEvent(
                    AuditType.LOGIN, null, "", "SESSION_INVALID", "会话失效", "SESSION", "登录会话",
                    "", "", "FAILED", TraceContext.current().orElse(""), request.getRemoteAddr(),
                    userAgent(request), "{\"errorCode\":\"" + exception.getErrorCode().code() + "\"}"));
        } catch (RuntimeException auditFailure) {
            LOG.warn("[审计写入失败] action=SESSION_INVALID result=FAILED");
        }
    }

    private String userAgent(HttpServletRequest request) {
        String userAgent = request.getHeader("User-Agent");
        return userAgent == null ? "" : userAgent;
    }
}
