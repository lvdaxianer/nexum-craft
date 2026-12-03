package com.nexumcraft.platform.auth.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;

/**
 * 验证开发环境认证配置的安全默认值。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
class DevAuthConfigurationTest {
    /**
     * 开发环境应提供可被环境变量覆盖的默认管理员密码。
     *
     * @throws IOException 读取开发配置失败
     */
    @Test
    void shouldProvideOverridableDevelopmentAdminPassword() throws IOException {
        var resource = new ClassPathResource("application-dev.yml");
        var propertySources = new YamlPropertySourceLoader().load("application-dev", resource);

        var passwordProperty = propertySources.stream()
                .map(propertySource -> propertySource.getProperty("nexum.auth.admin.password"))
                .filter(Objects::nonNull)
                .findFirst();

        assertThat(passwordProperty).contains("${NEXUM_AUTH_ADMIN_PASSWORD:Thing@123456}");
    }
}
