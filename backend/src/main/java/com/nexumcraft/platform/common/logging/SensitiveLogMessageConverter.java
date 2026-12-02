package com.nexumcraft.platform.common.logging;

import ch.qos.logback.classic.pattern.ClassicConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;

/**
 * Logback 消息转换器，统一处理普通日志消息的敏感字段。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public class SensitiveLogMessageConverter extends ClassicConverter {
    /**
     * 返回已脱敏的格式化日志消息。
     *
     * @param event Logback 日志事件
     * @return 安全日志消息
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Override
    public String convert(ILoggingEvent event) {
        return SensitiveLogSanitizer.sanitize(event.getFormattedMessage());
    }
}
