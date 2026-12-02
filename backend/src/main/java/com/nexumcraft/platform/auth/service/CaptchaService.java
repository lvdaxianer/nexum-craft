package com.nexumcraft.platform.auth.service;

import com.nexumcraft.platform.auth.config.AuthProperties;
import com.nexumcraft.platform.auth.domain.LoginCaptcha;
import com.nexumcraft.platform.auth.repository.LoginCaptchaRepository;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 管理登录验证码的生成、校验和一次性消费。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Service
public class CaptchaService {
    private static final String UUID_SEPARATOR = "-";
    private static final String IMAGE_DATA_PREFIX = "data:image/svg+xml;base64,";
    private static final int IMAGE_WIDTH = 120;
    private static final int IMAGE_HEIGHT = 40;
    private static final int TEXT_X = 60;
    private static final int TEXT_Y = 28;
    private static final int TEXT_SIZE = 23;

    private final LoginCaptchaRepository repository;
    private final AuthProperties properties;
    private final Clock clock;
    private final CaptchaCodeGenerator codeGenerator;

    /**
     * 创建验证码服务。
     *
     * @param repository 验证码仓储
     * @param properties 认证配置
     * @param clock UTC 时间来源
     * @param codeGenerator 验证码生成策略
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public CaptchaService(
            LoginCaptchaRepository repository,
            AuthProperties properties,
            Clock clock,
            CaptchaCodeGenerator codeGenerator) {
        this.repository = repository;
        this.properties = properties;
        this.clock = clock;
        this.codeGenerator = codeGenerator;
    }

    /**
     * 创建新的验证码挑战。
     *
     * @param platformId 平台标识
     * @return 验证码挑战
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Transactional
    public CaptchaChallenge create(String platformId) {
        String answer = normalize(codeGenerator.generate());
        String captchaId = UUID.randomUUID().toString().replace(UUID_SEPARATOR, "");
        Instant expiresAt = clock.instant().plus(properties.getCaptchaTtl());
        repository.save(new LoginCaptcha(
                platformId, captchaId, AuthSecretDigest.hash(answer), expiresAt));
        return new CaptchaChallenge(captchaId, renderSvg(answer), expiresAt);
    }

    /**
     * 校验验证码并在成功或达到失败上限时消费。
     *
     * @param platformId 平台标识
     * @param captchaId 验证码标识
     * @param answer 用户输入
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Transactional
    public void verifyAndConsume(String platformId, String captchaId, String answer) {
        if (!StringUtils.hasText(captchaId) || !StringUtils.hasText(answer)) {
            throw invalidCaptcha();
        }
        LoginCaptcha captcha = repository.findByPlatformIdAndCaptchaId(platformId, captchaId)
                .orElseThrow(this::invalidCaptcha);
        Instant now = clock.instant();
        if (captcha.getConsumedAt() != null
                || !captcha.getExpiresAt().isAfter(now)
                || captcha.getFailedAttempts() >= properties.getCaptchaMaxAttempts()) {
            throw invalidCaptcha();
        }
        String expectedHash = captcha.getAnswerHash();
        String actualHash = AuthSecretDigest.hash(normalize(answer));
        if (!MessageDigest.isEqual(
                expectedHash.getBytes(StandardCharsets.UTF_8),
                actualHash.getBytes(StandardCharsets.UTF_8))) {
            captcha.recordFailure(now, properties.getCaptchaMaxAttempts());
            repository.save(captcha);
            throw invalidCaptcha();
        }
        captcha.consume(now);
        repository.save(captcha);
    }

    /**
     * 删除过期验证码，限制短期认证数据的存储增长。
     *
     * @return 删除记录数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Transactional
    public int cleanupExpired() {
        return repository.deleteByExpiresAtBefore(clock.instant());
    }

    /**
     * 归一化验证码输入，避免大小写造成不必要失败。
     *
     * @param answer 原始输入
     * @return 归一化输入
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private String normalize(String answer) {
        return answer.trim().toUpperCase(Locale.ROOT);
    }

    /**
     * 构造稳定的验证码错误。
     *
     * @return 验证码异常
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private AuthException invalidCaptcha() {
        return new AuthException(ApiErrorCode.CAPTCHA_INVALID);
    }

    /**
     * 渲染可内嵌展示的简单 SVG 验证码。
     *
     * @param answer 验证码文本
     * @return SVG data URL
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private String renderSvg(String answer) {
        String svg = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"" + IMAGE_WIDTH
                + "\" height=\"" + IMAGE_HEIGHT + "\">"
                + "<rect width=\"" + IMAGE_WIDTH + "\" height=\"" + IMAGE_HEIGHT
                + "\" fill=\"#f3f4f6\"/>"
                + "<path d=\"M5 12L115 30M10 34L110 6\" stroke=\"#c4b5fd\" stroke-width=\"2\"/>"
                + "<text x=\"" + TEXT_X + "\" y=\"" + TEXT_Y + "\" text-anchor=\"middle\" font-size=\""
                + TEXT_SIZE + "\" "
                + "font-family=\"monospace\" font-weight=\"700\" fill=\"#111827\">"
                + answer + "</text></svg>";
        return IMAGE_DATA_PREFIX + Base64.getEncoder()
                .encodeToString(svg.getBytes(StandardCharsets.UTF_8));
    }
}
