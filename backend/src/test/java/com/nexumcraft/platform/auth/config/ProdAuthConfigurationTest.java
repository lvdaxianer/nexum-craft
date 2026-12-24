package com.nexumcraft.platform.auth.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;

/**
 * 验证生产环境管理员配置不会静默跳过初始化。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-24
 */
class ProdAuthConfigurationTest {
    /**
     * 生产环境应默认使用 admin 用户名、要求密码通过环境变量注入。
     *
     * @throws IOException 读取生产配置失败
     */
    @Test
    void shouldRequireProductionAdminCredentials() throws IOException {
        var resource = new ClassPathResource("application-prod.yml");
        var propertySources = new YamlPropertySourceLoader().load("application-prod", resource);

        var usernameProperty = propertySources.stream()
                .map(propertySource -> propertySource.getProperty("nexum.auth.admin.username"))
                .filter(Objects::nonNull)
                .findFirst();
        var passwordProperty = propertySources.stream()
                .map(propertySource -> propertySource.getProperty("nexum.auth.admin.password"))
                .filter(Objects::nonNull)
                .findFirst();
        var requiredProperty = propertySources.stream()
                .map(propertySource -> propertySource.getProperty("nexum.auth.admin.required"))
                .filter(Objects::nonNull)
                .findFirst();

        assertThat(usernameProperty).contains("${NEXUM_AUTH_ADMIN_USERNAME:admin}");
        assertThat(passwordProperty).contains("${NEXUM_AUTH_ADMIN_PASSWORD:}");
        assertThat(requiredProperty).contains("${NEXUM_AUTH_ADMIN_REQUIRED:true}");
    }
}
