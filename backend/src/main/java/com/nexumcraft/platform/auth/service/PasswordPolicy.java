package com.nexumcraft.platform.auth.service;

import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 平台统一密码安全策略。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Component
public class PasswordPolicy {
    private static final int MIN_LENGTH = 12;
    private static final int MAX_LENGTH = 128;
    private static final int REQUIRED_CATEGORIES = 3;
    private static final Set<String> COMMON_WEAK_PASSWORDS = Set.of(
            "password", "password123", "admin123", "qwerty", "qwertyuiop",
            "letmein123", "welcome123", "123456789012");

    /**
     * 校验密码，不符合策略时抛出内部异常。
     *
     * @param username 用户名，可为空
     * @param password 原始密码
     * @throws PasswordPolicyViolationException 密码不符合策略
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void validate(String username, String password) {
        if (!StringUtils.hasText(password)) {
            throw violation("password is blank");
        }
        int length = password.codePointCount(0, password.length());
        if (length < MIN_LENGTH || length > MAX_LENGTH) {
            throw violation("password length is outside the allowed range");
        }
        if (password.codePoints().anyMatch(Character::isWhitespace)) {
            throw violation("password contains whitespace");
        }
        String normalized = password.toLowerCase(Locale.ROOT);
        String normalizedWithoutSymbols = normalized.codePoints()
                .filter(Character::isLetterOrDigit)
                .collect(StringBuilder::new,
                        StringBuilder::appendCodePoint,
                        StringBuilder::append)
                .toString();
        if (COMMON_WEAK_PASSWORDS.contains(normalized)
                || COMMON_WEAK_PASSWORDS.contains(normalizedWithoutSymbols)) {
            throw violation("password is commonly weak");
        }
        if (StringUtils.hasText(username)
                && normalized.contains(username.trim().toLowerCase(Locale.ROOT))) {
            throw violation("password contains username");
        }
        int categories = 0;
        if (password.codePoints().anyMatch(Character::isUpperCase)) {
            categories++;
        }
        if (password.codePoints().anyMatch(Character::isLowerCase)) {
            categories++;
        }
        if (password.codePoints().anyMatch(Character::isDigit)) {
            categories++;
        }
        if (password.codePoints().anyMatch(codePoint -> !Character.isLetterOrDigit(codePoint)
                && !Character.isWhitespace(codePoint))) {
            categories++;
        }
        if (categories < REQUIRED_CATEGORIES) {
            throw violation("password does not contain enough character categories");
        }
    }

    private PasswordPolicyViolationException violation(String message) {
        return new PasswordPolicyViolationException(message);
    }
}
