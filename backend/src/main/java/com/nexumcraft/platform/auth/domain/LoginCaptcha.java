package com.nexumcraft.platform.auth.domain;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

/**
 * 平台登录验证码的短期持久化记录，只保存答案摘要。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Entity
@Table(name = "login_captchas")
public class LoginCaptcha extends BasePlatformEntity {
    @Column(name = "captcha_id", nullable = false, length = 64)
    private String captchaId;

    @Column(name = "answer_hash", nullable = false, length = 64)
    private String answerHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "failed_attempts", nullable = false)
    private int failedAttempts;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    @Version
    @Column(nullable = false)
    private Long version;

    /**
     * 提供给 JPA 的无参构造函数。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    protected LoginCaptcha() {
    }

    /**
     * 创建验证码记录。
     *
     * @param platformId 平台标识
     * @param captchaId 验证码标识
     * @param answerHash 验证答案摘要
     * @param expiresAt 过期时间
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public LoginCaptcha(String platformId, String captchaId, String answerHash, Instant expiresAt) {
        super(platformId);
        this.captchaId = captchaId;
        this.answerHash = answerHash;
        this.expiresAt = expiresAt;
        this.version = 0L;
    }

    /**
     * 记录一次错误尝试，达到上限时立即消费验证码。
     *
     * @param failedAt 错误时间
     * @param maxAttempts 最大尝试次数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void recordFailure(Instant failedAt, int maxAttempts) {
        failedAttempts++;
        if (failedAttempts >= maxAttempts) {
            consumedAt = failedAt;
        }
    }

    /**
     * 消费当前验证码。
     *
     * @param consumedAt 消费时间
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void consume(Instant consumedAt) {
        this.consumedAt = consumedAt;
    }

    /**
     * 返回验证码标识。
     *
     * @return 验证码标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getCaptchaId() {
        return captchaId;
    }

    /**
     * 返回答案摘要。
     *
     * @return 答案摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getAnswerHash() {
        return answerHash;
    }

    /**
     * 返回过期时间。
     *
     * @return 过期时间
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public Instant getExpiresAt() {
        return expiresAt;
    }

    /**
     * 返回失败次数。
     *
     * @return 失败次数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public int getFailedAttempts() {
        return failedAttempts;
    }

    /**
     * 返回消费时间。
     *
     * @return 消费时间，未消费时为空
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public Instant getConsumedAt() {
        return consumedAt;
    }
}
