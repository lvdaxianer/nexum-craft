package com.nexumcraft.platform.auth.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;

/**
 * 认证接口阶段性安全配置，Bearer 授权链在后续权限任务中收紧。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Configuration
public class AuthEndpointSecurityConfiguration {
    /**
     * 关闭默认表单和 Basic 登录，避免默认安全配置拦截登录接口。
     *
     * @param http Spring Security HTTP 配置器
     * @return 当前阶段的安全过滤链
     * @throws Exception 安全配置失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Bean
    public SecurityFilterChain authEndpointSecurityFilterChain(HttpSecurity http) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(authorize -> authorize.anyRequest().permitAll());
        return http.build();
    }
}
