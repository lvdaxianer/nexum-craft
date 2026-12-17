package com.nexumcraft.platform.auth.config;

import com.nexumcraft.platform.auth.security.ApiAccessDeniedHandler;
import com.nexumcraft.platform.auth.security.ApiAuthenticationEntryPoint;
import com.nexumcraft.platform.auth.security.SessionBearerAuthenticationFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.http.HttpMethod;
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
            ApiAccessDeniedHandler accessDeniedHandler) throws Exception {
        configureDefaults(http);
        configureAuthorization(http, bearerFilter, entryPoint, accessDeniedHandler);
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
            ApiAccessDeniedHandler accessDeniedHandler) throws Exception {
        http.exceptionHandling(exception -> exception
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .addFilterBefore(bearerFilter, AnonymousAuthenticationFilter.class)
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(
                                "/api/v1/auth/login",
                                "/api/v1/auth/captcha",
                                "/api/v1/auth/refresh",
                                "/api/v1/auth/me",
                                "/api/v1/auth/logout",
                                "/actuator/health",
                                "/actuator/info")
                        .permitAll()
                        .requestMatchers("/api/v1/admin/**")
                        .hasAuthority("platform:user:manage")
                        .requestMatchers(
                                "/api/v1/organization/roles",
                                "/api/v1/organization/permissions",
                                "/api/v1/organization/roles/*/permissions")
                        .hasAuthority("platform:user:manage")
                        .requestMatchers("/api/v1/audit/logs", "/api/v1/audit/logs/**")
                        .hasAuthority("platform:user:manage")
                        .requestMatchers(
                                HttpMethod.POST, "/api/v1/models", "/api/v1/models/**")
                        .hasAuthority("platform:user:manage")
                        .requestMatchers(
                                HttpMethod.PUT, "/api/v1/platform/settings")
                        .hasAuthority("platform:user:manage")
                        .requestMatchers(
                                HttpMethod.PUT, "/api/v1/models/**")
                        .hasAuthority("platform:user:manage")
                        .requestMatchers(
                                HttpMethod.DELETE, "/api/v1/models/**")
                        .hasAuthority("platform:user:manage")
                        .requestMatchers(
                                HttpMethod.GET, "/api/v1/skills", "/api/v1/skills/**")
                        .hasAnyAuthority("platform:skill:read", "platform:skill:manage",
                                "platform:user:manage")
                        .requestMatchers(
                                "/api/v1/skills", "/api/v1/skills/**")
                        .hasAnyAuthority("platform:skill:manage", "platform:user:manage")
                        .requestMatchers(
                                HttpMethod.GET, "/api/v1/prompts", "/api/v1/prompts/**")
                        .hasAnyAuthority("platform:skill:read", "platform:skill:manage",
                                "platform:user:manage")
                        .requestMatchers(
                                "/api/v1/prompts", "/api/v1/prompts/**")
                        .hasAnyAuthority("platform:skill:manage", "platform:user:manage")
                        .requestMatchers(
                                HttpMethod.GET, "/api/v1/scenario-templates",
                                "/api/v1/scenario-templates/**")
                        .hasAnyAuthority("platform:skill:read", "platform:skill:manage",
                                "platform:user:manage")
                        .requestMatchers(
                                "/api/v1/scenario-templates", "/api/v1/scenario-templates/**")
                        .hasAnyAuthority("platform:skill:manage", "platform:user:manage")
                        .requestMatchers("/api/v1/**")
                        .authenticated()
                        .anyRequest()
                        .permitAll());
    }
}
