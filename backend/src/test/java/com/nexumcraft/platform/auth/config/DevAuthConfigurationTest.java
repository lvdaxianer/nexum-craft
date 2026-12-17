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

    /**
     * 开发环境应默认使用 admin 用户并允许启动时同步既有密码。
     *
     * @throws IOException 读取开发配置失败
     */
    @Test
    void shouldEnableDevelopmentAdminPasswordSynchronization() throws IOException {
        var resource = new ClassPathResource("application-dev.yml");
        var propertySources = new YamlPropertySourceLoader().load("application-dev", resource);

        var usernameProperty = propertySources.stream()
                .map(propertySource -> propertySource.getProperty("nexum.auth.admin.username"))
                .filter(Objects::nonNull)
                .findFirst();
        var syncPasswordProperty = propertySources.stream()
                .map(propertySource -> propertySource.getProperty("nexum.auth.admin.sync-password"))
                .filter(Objects::nonNull)
                .findFirst();

        assertThat(usernameProperty).contains("${NEXUM_AUTH_ADMIN_USERNAME:admin}");
        assertThat(syncPasswordProperty).contains("${NEXUM_AUTH_ADMIN_SYNC_PASSWORD:true}");
    }

    /**
     * 开发环境应提供可被环境变量覆盖的默认开发者凭据。
     *
     * @throws IOException 读取开发配置失败
     */
    @Test
    void shouldProvideOverridableDevelopmentUserCredentials() throws IOException {
        var resource = new ClassPathResource("application-dev.yml");
        var propertySources = new YamlPropertySourceLoader().load("application-dev", resource);

        var usernameProperty = propertySources.stream()
                .map(propertySource -> propertySource.getProperty("nexum.auth.developer.username"))
                .filter(Objects::nonNull)
                .findFirst();
        var passwordProperty = propertySources.stream()
                .map(propertySource -> propertySource.getProperty("nexum.auth.developer.password"))
                .filter(Objects::nonNull)
                .findFirst();

        assertThat(usernameProperty).contains("${NEXUM_AUTH_DEVELOPER_USERNAME:developer}");
        assertThat(passwordProperty).contains("${NEXUM_AUTH_DEVELOPER_PASSWORD:DevUser@2026}");
    }
}
