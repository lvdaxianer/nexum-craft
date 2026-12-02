package com.nexumcraft.platform.auth.domain;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 平台用户的可撤销登录会话。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Entity
@Table(name = "user_sessions")
public class UserSession extends BasePlatformEntity {
    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "token_hash", nullable = false, length = 128)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "last_seen_at")
    private Instant lastSeenAt;

    /**
     * 提供给 JPA 的无参构造函数。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    protected UserSession() {
    }

    /**
     * 创建用户会话。
     *
     * @param platformId 平台标识
     * @param userId 用户主键
     * @param tokenHash 会话令牌哈希
     * @param expiresAt 过期时间
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public UserSession(String platformId, Long userId, String tokenHash, Instant expiresAt) {
        super(platformId);
        this.userId = userId;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }

    /**
     * 撤销当前会话。
     *
     * @param revokedAt 撤销时间
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void revoke(Instant revokedAt) {
        this.revokedAt = revokedAt;
    }

    /**
     * 更新会话最近使用时间。
     *
     * @param lastSeenAt 最近使用时间
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void markSeen(Instant lastSeenAt) {
        this.lastSeenAt = lastSeenAt;
    }

    /**
     * 返回用户主键。
     *
     * @return 用户主键
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public Long getUserId() {
        return userId;
    }

    /**
     * 返回会话令牌哈希。
     *
     * @return 会话令牌哈希
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getTokenHash() {
        return tokenHash;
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
     * 返回撤销时间。
     *
     * @return 撤销时间，未撤销时为空
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public Instant getRevokedAt() {
        return revokedAt;
    }

    /**
     * 返回最近使用时间。
     *
     * @return 最近使用时间，尚未使用时为空
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public Instant getLastSeenAt() {
        return lastSeenAt;
    }
}
