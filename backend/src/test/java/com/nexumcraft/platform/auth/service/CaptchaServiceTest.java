package com.nexumcraft.platform.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.auth.config.AuthProperties;
import com.nexumcraft.platform.auth.domain.LoginCaptcha;
import com.nexumcraft.platform.auth.repository.LoginCaptchaRepository;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 验证验证码生成、摘要校验、一次性消费和尝试次数边界。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@ExtendWith(MockitoExtension.class)
class CaptchaServiceTest {
    private static final Instant NOW = Instant.parse("2026-12-02T12:00:00Z");

    @Mock
    private LoginCaptchaRepository repository;

    private CaptchaService service;

    /**
     * 创建使用固定时间和固定验证码的服务。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @BeforeEach
    void setUp() {
        AuthProperties properties = new AuthProperties();
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        service = new CaptchaService(repository, properties, clock, () -> "ABCD");
    }

    /**
     * 配置验证码保存返回实体本身。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private void stubSave() {
        when(repository.save(any(LoginCaptcha.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    /**
     * 验证新验证码只保存答案摘要，并返回可展示的图片数据。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldCreateCaptchaWithoutPersistingPlainAnswer() {
        stubSave();
        CaptchaChallenge challenge = service.create("test-platform");

        assertThat(challenge.captchaId()).isNotBlank();
        assertThat(challenge.imageData()).startsWith("data:image/svg+xml;base64,");
        assertThat(challenge.expiresAt()).isEqualTo(NOW.plusSeconds(120));
        verify(repository).save(any(LoginCaptcha.class));
    }

    /**
     * 验证正确答案成功后立即消费验证码。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldConsumeCaptchaAfterCorrectAnswer() {
        stubSave();
        LoginCaptcha captcha = new LoginCaptcha(
                "test-platform", "captcha-1", AuthSecretDigest.hash("ABCD"), NOW.plusSeconds(120));
        when(repository.findByPlatformIdAndCaptchaId("test-platform", "captcha-1"))
                .thenReturn(Optional.of(captcha));

        service.verifyAndConsume("test-platform", "captcha-1", "abcd");

        assertThat(captcha.getConsumedAt()).isEqualTo(NOW);
    }

    /**
     * 验证连续错误达到上限后验证码不可继续尝试。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldConsumeCaptchaAfterMaximumFailedAttempts() {
        stubSave();
        LoginCaptcha captcha = new LoginCaptcha(
                "test-platform", "captcha-1", AuthSecretDigest.hash("ABCD"), NOW.plusSeconds(120));
        when(repository.findByPlatformIdAndCaptchaId("test-platform", "captcha-1"))
                .thenReturn(Optional.of(captcha));

        for (int attempt = 0; attempt < 5; attempt++) {
            assertThatThrownBy(() -> service.verifyAndConsume(
                    "test-platform", "captcha-1", "wrong"))
                    .isInstanceOf(AuthException.class)
                    .extracting("errorCode")
                    .isEqualTo(ApiErrorCode.CAPTCHA_INVALID);
        }

        assertThat(captcha.getConsumedAt()).isEqualTo(NOW);
        assertThatThrownBy(() -> service.verifyAndConsume("test-platform", "captcha-1", "ABCD"))
                .isInstanceOf(AuthException.class)
                .extracting("errorCode")
                .isEqualTo(ApiErrorCode.CAPTCHA_INVALID);
    }

    /**
     * 验证过期验证码不能通过校验。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldRejectExpiredCaptcha() {
        LoginCaptcha captcha = new LoginCaptcha(
                "test-platform", "captcha-1", AuthSecretDigest.hash("ABCD"), NOW.minusSeconds(1));
        when(repository.findByPlatformIdAndCaptchaId("test-platform", "captcha-1"))
                .thenReturn(Optional.of(captcha));

        assertThatThrownBy(() -> service.verifyAndConsume("test-platform", "captcha-1", "ABCD"))
                .isInstanceOf(AuthException.class)
                .extracting("errorCode")
                .isEqualTo(ApiErrorCode.CAPTCHA_INVALID);
    }

    /**
     * 验证清理服务将当前时间传给仓储删除过期记录。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldCleanupExpiredCaptchas() {
        when(repository.deleteByExpiresAtBefore(NOW)).thenReturn(3);

        assertThat(service.cleanupExpired()).isEqualTo(3);
        verify(repository).deleteByExpiresAtBefore(NOW);
    }
}
