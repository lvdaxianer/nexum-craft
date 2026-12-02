package com.nexumcraft.platform.common.logging;

import java.util.regex.Pattern;

/**
 * 在日志框架转换阶段遮蔽常见凭据字段并限制文本长度。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
final class SensitiveLogSanitizer {
    private static final int MAX_LOG_TEXT_LENGTH = 16_384;
    private static final Pattern SENSITIVE_FIELD = Pattern.compile(
            "(?i)((?:password|token|secret|api[-_]?key)(?:\\\"\\s*)?(?:=|:)\\s*\\\"?)[^\\s,;\\\"}]+");

    private SensitiveLogSanitizer() {
    }

    /**
     * 遮蔽凭据字段并截断无界文本。
     *
     * @param text 待处理日志文本
     * @return 安全且有界的日志文本
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    static String sanitize(String text) {
        String masked = mask(text);
        return masked.length() <= MAX_LOG_TEXT_LENGTH
                ? masked
                : masked.substring(0, MAX_LOG_TEXT_LENGTH) + "...[truncated]";
    }

    /**
     * 遮蔽常见凭据字段的值。
     *
     * @param text 待处理文本
     * @return 已遮蔽文本
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private static String mask(String text) {
        if (text == null) {
            return "";
        }
        return SENSITIVE_FIELD.matcher(text).replaceAll("$1***");
    }
}
