package com.nexumcraft.platform.auth.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/**
 * 验证统一密码策略的安全边界。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
class PasswordPolicyTest {
    private final PasswordPolicy policy = new PasswordPolicy();

    @Test
    void shouldAcceptPasswordWithThreeCharacterCategories() {
        assertThatCode(() -> policy.validate("alice", "StrongPass123"))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldRejectShortPassword() {
        assertThatThrownBy(() -> policy.validate("alice", "Aa1!short"))
                .isInstanceOf(PasswordPolicyViolationException.class);
    }

    @Test
    void shouldRejectPasswordWithWhitespace() {
        assertThatThrownBy(() -> policy.validate("alice", "Strong Pass123"))
                .isInstanceOf(PasswordPolicyViolationException.class);
    }

    @Test
    void shouldRejectPasswordContainingUsername() {
        assertThatThrownBy(() -> policy.validate("Alice", "AliceSecure123!"))
                .isInstanceOf(PasswordPolicyViolationException.class);
    }

    @Test
    void shouldRejectCommonWeakPassword() {
        assertThatThrownBy(() -> policy.validate("alice", "Password123!"))
                .isInstanceOf(PasswordPolicyViolationException.class);
    }

    @Test
    void shouldRejectPasswordContainingWhitespaceEvenWhenOtherwiseComplex() {
        assertThatThrownBy(() -> policy.validate("alice", "Strong Pass-123"))
                .isInstanceOf(PasswordPolicyViolationException.class);
    }

    @Test
    void shouldRejectPasswordWithFewerThanThreeCategories() {
        assertThatThrownBy(() -> policy.validate("alice", "onlylowercase12"))
                .isInstanceOf(PasswordPolicyViolationException.class);
    }
}
