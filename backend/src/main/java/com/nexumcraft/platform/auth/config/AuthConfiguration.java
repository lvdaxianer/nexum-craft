package com.nexumcraft.platform.auth.config;

import com.nexumcraft.platform.auth.repository.PasswordEncryptionNonceRepository;
import com.nexumcraft.platform.auth.service.PasswordEncryptionService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.time.Clock;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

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

    /**
     * 创建密码应用层加密服务。
     *
     * @param properties 认证配置
     * @param nonceRepository nonce 消费记录仓库
     * @param clock 统一 UTC 时钟
     * @param environment Spring 环境
     * @return 密码加密服务
     */
    @Bean
    public PasswordEncryptionService passwordEncryptionService(
            AuthProperties properties,
            PasswordEncryptionNonceRepository nonceRepository,
            Clock clock,
            Environment environment) {
        return PasswordEncryptionService.fromConfiguration(
                properties.getPasswordEncryptionPrivateKey(),
                properties.getPasswordEncryptionKeyId(),
                properties.getPasswordEncryptionClockSkew(),
                nonceRepository,
                clock,
                environment.acceptsProfiles(Profiles.of("prod")));
    }
}
