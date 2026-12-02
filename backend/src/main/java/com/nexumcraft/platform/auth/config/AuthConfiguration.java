package com.nexumcraft.platform.auth.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.time.Clock;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 认证基础组件配置。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Configuration
public class AuthConfiguration {
    /**
     * 创建带算法标识的密码摘要器，便于未来平滑升级算法。
     *
     * @return 密码摘要器
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    /**
     * 提供统一 UTC 时钟，便于会话过期测试和生产时间语义一致。
     *
     * @return UTC 时钟
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Bean
    public Clock authClock() {
        return Clock.systemUTC();
    }
}
