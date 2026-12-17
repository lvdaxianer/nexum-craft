package com.nexumcraft.platform.auth.web;

import com.nexumcraft.platform.auth.service.AuthException;
import com.nexumcraft.platform.auth.service.AuthLoginResult;
import com.nexumcraft.platform.auth.service.AuthService;
import com.nexumcraft.platform.auth.service.CaptchaService;
import com.nexumcraft.platform.auth.service.PasswordEncryptionService;
import com.nexumcraft.platform.auth.config.AuthProperties;
import com.nexumcraft.platform.auth.security.LoginRateLimiter;
import com.nexumcraft.platform.audit.annotation.AuditEvent;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台登录、当前身份和退出接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService authService;
    private final LoginRateLimiter loginRateLimiter;
    private final CaptchaService captchaService;
    private final AuthProperties authProperties;
    private final PasswordEncryptionService passwordEncryptionService;
    private final String platformId;

    /**
     * 创建认证控制器。
     *
     * @param authService 认证服务
     * @param loginRateLimiter 登录限流器
     * @param captchaService 验证码服务
     * @param passwordEncryptionService 密码应用层加密服务
     * @param authProperties 认证配置
     * @param platformId 当前平台标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public AuthController(
            AuthService authService,
            LoginRateLimiter loginRateLimiter,
            CaptchaService captchaService,
            PasswordEncryptionService passwordEncryptionService,
            AuthProperties authProperties,
            @Value("${nexum.platform-id}") String platformId) {
        this.authService = authService;
        this.loginRateLimiter = loginRateLimiter;
        this.captchaService = captchaService;
        this.passwordEncryptionService = passwordEncryptionService;
        this.authProperties = authProperties;
        this.platformId = platformId;
    }

    /**
     * 返回当前密码应用层加密公钥。
     *
     * @return 公钥响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @GetMapping("/password-key")
    public ApiResponse<PasswordKeyResponse> passwordKey() {
        return ApiResponse.success(passwordEncryptionService.publicKey());
    }

    /**
     * 处理用户登录。
     *
     * @param request 登录请求
     * @param servletRequest HTTP 请求
     * @return 登录凭证和用户摘要，刷新凭证通过 HttpOnly Cookie 返回
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @PostMapping("/login")
    @AuditEvent(action = "LOGIN", actionLabel = "登录", targetType = "ACCOUNT",
            targetTypeLabel = "账号", actorAccountExpression = "#p0.username()",
            targetIdExpression = "#p0.username()", targetNameExpression = "#p0.username()")
    public ResponseEntity<ApiResponse<LoginResponse>> login(
            @Valid @RequestBody LoginRequest request, HttpServletRequest servletRequest) {
        String remoteAddress = servletRequest.getRemoteAddr();
        if (!loginRateLimiter.tryAcquire(remoteAddress, request.username())) {
            throw new AuthException(ApiErrorCode.RATE_LIMITED);
        }
        AuthLoginResult result = authService.login(request, platformId);
        loginRateLimiter.reset(remoteAddress, request.username());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie(result))
                .body(ApiResponse.success(result.response()));
    }

    /**
     * 轮换 Refresh Token 并返回新的 Access Token。
     *
     * @param refreshToken HttpOnly Cookie 中的刷新凭证
     * @return 新登录凭证和用户摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @PostMapping("/refresh")
    @AuditEvent(action = "SESSION_REFRESHED", actionLabel = "刷新登录会话",
            targetType = "SESSION", targetTypeLabel = "登录会话")
    public ResponseEntity<ApiResponse<LoginResponse>> refresh(
            HttpServletRequest servletRequest) {
        String refreshToken = refreshToken(servletRequest);
        AuthLoginResult result = authService.refresh(refreshToken, platformId);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie(result))
                .body(ApiResponse.success(result.response()));
    }

    /**
     * 生成匿名登录验证码。
     *
     * @return 验证码响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @GetMapping("/captcha")
    public ApiResponse<CaptchaResponse> captcha() {
        return ApiResponse.success(CaptchaResponse.from(captchaService.create(platformId)));
    }

    private String refreshCookie(AuthLoginResult result) {
        var cookie = ResponseCookie.from(authProperties.getRefreshCookieName(), result.refreshToken())
                .httpOnly(true)
                .secure(authProperties.isRefreshCookieSecure())
                .sameSite(authProperties.getRefreshCookieSameSite())
                .path(authProperties.getRefreshCookiePath());
        if (result.rememberMe()) {
            cookie = cookie.maxAge(authProperties.getRefreshTokenTtl());
        }
        return cookie.build().toString();
    }

    /**
     * 返回当前认证用户摘要。
     *
     * @param authorization Authorization 请求头
     * @return 当前用户摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @GetMapping("/me")
    public ApiResponse<UserSummary> me(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return ApiResponse.success(authService.currentUser(authorization, platformId));
    }

    /**
     * 撤销当前认证会话。
     *
     * @param authorization Authorization 请求头
     * @return 无正文成功响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @PostMapping("/logout")
    @AuditEvent(action = "LOGOUT", actionLabel = "退出登录",
            targetType = "SESSION", targetTypeLabel = "登录会话")
    public ResponseEntity<Void> logout(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        authService.logout(authorization, platformId);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, clearRefreshCookie())
                .build();
    }

    private String clearRefreshCookie() {
        return ResponseCookie.from(authProperties.getRefreshCookieName(), "")
                .httpOnly(true)
                .secure(authProperties.isRefreshCookieSecure())
                .sameSite(authProperties.getRefreshCookieSameSite())
                .path(authProperties.getRefreshCookiePath())
                .maxAge(0)
                .build()
                .toString();
    }

    private String refreshToken(HttpServletRequest request) {
        if (request.getCookies() == null) {
            return null;
        }
        for (jakarta.servlet.http.Cookie cookie : request.getCookies()) {
            if (authProperties.getRefreshCookieName().equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
