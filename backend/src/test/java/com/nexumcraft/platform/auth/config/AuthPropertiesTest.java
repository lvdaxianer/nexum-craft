package com.nexumcraft.platform.auth.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

/**
 * 验证双 Token 和 Refresh Cookie 的默认认证配置。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
class AuthPropertiesTest {
    /**
     * 默认短 Token、长 Token 和 Cookie 参数应符合平台安全基线。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldUseSecureDualTokenDefaults() {
        AuthProperties properties = new AuthProperties();

        assertThat(properties.getAccessTokenTtl()).isEqualTo(Duration.ofMinutes(15));
        assertThat(properties.getRefreshTokenTtl()).isEqualTo(Duration.ofDays(7));
        assertThat(properties.getRefreshCookieName()).isEqualTo("NEXUM_REFRESH_TOKEN");
        assertThat(properties.getRefreshCookiePath()).isEqualTo("/api/v1/auth");
        assertThat(properties.getRefreshCookieSameSite()).isEqualTo("Lax");
        assertThat(properties.getCaptchaTtl()).isEqualTo(Duration.ofMinutes(2));
        assertThat(properties.getCaptchaMaxAttempts()).isEqualTo(5);
        assertThat(properties.getCaptchaCleanupInterval()).isEqualTo(Duration.ofMinutes(10));
    }
}
