package com.nexumcraft.platform.auth.domain;

import java.util.UUID;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

/**
 * 会话刷新凭证历史，仅保存摘要并记录是否已经消费。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Entity
@Table(name = "user_session_refresh_tokens")
public class RefreshTokenRecord extends BasePlatformEntity {
    @Column(name = "session_id", nullable = false)
    private UUID sessionId;

    @Column(name = "token_hash", nullable = false, length = 128)
    private String tokenHash;

    @Column(name = "token_version", nullable = false)
    private long tokenVersion;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    @Version
    @Column(nullable = false)
    private Long version;

    protected RefreshTokenRecord() {
    }

    /**
     * 创建刷新凭证历史记录。
     *
     * @param platformId 平台标识
     * @param sessionId 会话主键
     * @param tokenHash 刷新凭证摘要
     * @param tokenVersion 轮换版本
     * @param expiresAt 过期时间
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public RefreshTokenRecord(
            String platformId,
            UUID sessionId,
            String tokenHash,
            long tokenVersion,
            Instant expiresAt) {
        super(platformId);
        this.sessionId = sessionId;
        this.tokenHash = tokenHash;
        this.tokenVersion = tokenVersion;
        this.expiresAt = expiresAt;
        this.version = 0L;
    }

    /**
     * 标记刷新凭证已被消费。
     *
     * @param consumedAt 消费时间
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void consume(Instant consumedAt) {
        this.consumedAt = consumedAt;
    }

    public UUID getSessionId() {
        return sessionId;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public long getTokenVersion() {
        return tokenVersion;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getConsumedAt() {
        return consumedAt;
    }
}
