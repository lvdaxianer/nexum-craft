package com.nexumcraft.platform.common.logging;

import ch.qos.logback.classic.pattern.ThrowableProxyConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;

/**
 * Logback 异常转换器，统一处理异常消息和堆栈中的敏感字段。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public class SensitiveLogThrowableConverter extends ThrowableProxyConverter {
    /**
     * 返回已脱敏且有界的异常堆栈文本。
     *
     * @param event Logback 日志事件
     * @return 安全异常堆栈
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Override
    public String convert(ILoggingEvent event) {
        String stack = SensitiveLogSanitizer.sanitize(super.convert(event));
        return stack.isBlank() ? "" : System.lineSeparator() + stack;
    }
}
