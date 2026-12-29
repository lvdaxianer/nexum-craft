package com.nexumcraft.platform.auth.config;

import com.nexumcraft.platform.auth.security.ApiAccessDeniedHandler;
import com.nexumcraft.platform.auth.security.ApiAuthorizationManager;
import com.nexumcraft.platform.auth.security.ApiAuthenticationEntryPoint;
import com.nexumcraft.platform.auth.security.SessionBearerAuthenticationFilter;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;

/**
 * 平台 API 的无状态 Bearer 认证与权限配置。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Configuration
public class AuthEndpointSecurityConfiguration {
    /**
     * 关闭默认登录机制并配置平台 API 的认证、权限与统一错误响应。
     *
     * @param http Spring Security HTTP 配置器
     * @param bearerFilter Bearer 会话过滤器
     * @param entryPoint 未认证处理器
     * @param accessDeniedHandler 无权限处理器
     * @return 当前阶段的安全过滤链
     * @throws Exception 安全配置失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Bean
    public SecurityFilterChain authEndpointSecurityFilterChain(
            HttpSecurity http,
            SessionBearerAuthenticationFilter bearerFilter,
            ApiAuthenticationEntryPoint entryPoint,
            ApiAccessDeniedHandler accessDeniedHandler,
            ApiAuthorizationManager apiAuthorizationManager) throws Exception {
        configureDefaults(http);
        configureAuthorization(
                http, bearerFilter, entryPoint, accessDeniedHandler, apiAuthorizationManager);
        return http.build();
    }

    /**
     * 配置无状态 API 的基础安全策略。
     *
     * @param http Spring Security HTTP 配置器
     * @throws Exception 安全配置失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private void configureDefaults(HttpSecurity http) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(
                        SessionCreationPolicy.STATELESS));
    }

    /**
     * 配置 API 的错误处理、Bearer 过滤器和权限边界。
     *
     * @param http Spring Security HTTP 配置器
     * @param bearerFilter Bearer 会话过滤器
     * @param entryPoint 未认证处理器
     * @param accessDeniedHandler 无权限处理器
     * @throws Exception 安全配置失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private void configureAuthorization(
            HttpSecurity http,
            SessionBearerAuthenticationFilter bearerFilter,
            ApiAuthenticationEntryPoint entryPoint,
            ApiAccessDeniedHandler accessDeniedHandler,
            ApiAuthorizationManager apiAuthorizationManager) throws Exception {
        http.exceptionHandling(exception -> exception
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .addFilterBefore(bearerFilter, AnonymousAuthenticationFilter.class)
                .authorizeHttpRequests(authorize -> authorize
                        // StreamingResponseBody 会在初始请求后通过 ASYNC dispatch 继续写流。
                        // 首次请求已经完成 Bearer 认证；续发是容器内部产生的同一请求，
                        // 不应因无状态过滤器已清理上下文而再次被当成匿名请求。
                        .dispatcherTypeMatchers(DispatcherType.ASYNC)
                        .permitAll()
                        .requestMatchers(
                                "/api/v1/public/**",
                                "/api/v1/auth/login",
                                "/api/v1/auth/captcha",
                                "/api/v1/auth/password-key",
                                "/api/v1/auth/refresh",
                                "/api/v1/auth/me",
                                "/api/v1/auth/logout",
                                "/api/v1/security-probe-async",
                                "/actuator/health",
                                "/actuator/info")
                        .permitAll()
                        .requestMatchers("/api/v1/public/**")
                        .permitAll()
                        .requestMatchers("/api/v1/**")
                        .access(apiAuthorizationManager)
                        .anyRequest()
                        .permitAll());
    }
}
