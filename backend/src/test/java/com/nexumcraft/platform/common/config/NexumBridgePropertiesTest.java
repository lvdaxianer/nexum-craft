package com.nexumcraft.platform.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * 验证 Backend Runtime bridge 配置的启动前校验边界。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
class NexumBridgePropertiesTest {
    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    /** 空令牌必须被配置校验拒绝，避免服务启动后延迟产生 Runtime 401。 */
    @Test
    void rejectsBlankBridgeToken() {
        NexumBridgeProperties properties = new NexumBridgeProperties();
        properties.setToken(" ");

        assertThat(validator.validate(properties))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactly("token");
    }

    /** 非空令牌应通过配置校验。 */
    @Test
    void acceptsConfiguredBridgeToken() {
        NexumBridgeProperties properties = new NexumBridgeProperties();
        properties.setToken("runtime-token");

        assertThat(validator.validate(properties)).isEmpty();
    }

    /** Spring 配置绑定遇到空令牌时必须启动失败。 */
    @Test
    void failsApplicationContextWhenBridgeTokenIsBlank() {
        new ApplicationContextRunner()
                .withUserConfiguration(BridgePropertiesConfiguration.class)
                .withPropertyValues("nexum.bridge.token= ")
                .run(context -> assertThat(context).hasFailed());
    }

    /** Spring 配置缺少令牌时必须启动失败。 */
    @Test
    void failsApplicationContextWhenBridgeTokenIsMissing() {
        new ApplicationContextRunner()
                .withUserConfiguration(BridgePropertiesConfiguration.class)
                .run(context -> assertThat(context).hasFailed());
    }

    /** Spring 配置绑定遇到有效令牌时应正常创建配置 Bean。 */
    @Test
    void startsApplicationContextWhenBridgeTokenIsConfigured() {
        new ApplicationContextRunner()
                .withUserConfiguration(BridgePropertiesConfiguration.class)
                .withPropertyValues("nexum.bridge.token=runtime-token")
                .run(context -> assertThat(context).hasSingleBean(NexumBridgeProperties.class));
    }

    /** 为配置绑定测试注册 Runtime bridge 配置。 */
    @EnableConfigurationProperties(NexumBridgeProperties.class)
    private static class BridgePropertiesConfiguration {
    }
}
