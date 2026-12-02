package com.nexumcraft.platform.common.logging;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.spi.LoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxy;
import org.junit.jupiter.api.Test;

/**
 * 验证日志敏感字段遮蔽和长度边界。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
class SensitiveLogSanitizerTest {
    /**
     * 验证常见凭据值不会出现在渲染后的日志文本中。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldMaskCredentialValuesAndBoundLength() {
        String text = SensitiveLogSanitizer.sanitize(
                "password=plain-password token=plain-token apiKey=plain-key");

        assertThat(text).doesNotContain("plain-password", "plain-token", "plain-key");
        assertThat(text).contains("password=***", "token=***", "apiKey=***");
    }

    /**
     * 验证异常堆栈转换器同样遮蔽凭据字段。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldMaskCredentialValuesInThrowable() {
        LoggingEvent event = new LoggingEvent();
        event.setThrowableProxy(new ThrowableProxy(new IllegalStateException("token=internal-secret")));

        String stack = new SensitiveLogThrowableConverter().convert(event);

        assertThat(stack).doesNotContain("internal-secret");
        assertThat(stack).contains("token=***");
    }
}
