package com.nexumcraft.platform;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 验证后端应用可以在测试配置下启动。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@SpringBootTest
@ActiveProfiles("test")
class NexumCraftApplicationTest {

    @Value("${spring.application.name}")
    private String applicationName;

    /**
     * 验证 Spring 应用上下文和应用名称配置存在。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldStartWithTestProfile() {
        assertThat(applicationName).isEqualTo("nexum-craft-backend");
    }
}
