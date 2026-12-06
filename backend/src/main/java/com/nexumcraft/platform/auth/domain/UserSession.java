package com.nexumcraft.platform.auth.domain;

import java.util.UUID;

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
    private static final long INITIAL_REFRESH_TOKEN_VERSION = 1L;
    private static final String DEFAULT_REVOKE_REASON = "USER_LOGOUT";

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "token_hash", nullable = false, length = 128)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "refresh_token_hash", length = 128)
    private String refreshTokenHash;

    @Column(name = "refresh_expires_at")
    private Instant refreshExpiresAt;

    @Column(name = "refresh_token_version", nullable = false)
    private long refreshTokenVersion = INITIAL_REFRESH_TOKEN_VERSION;

    @Column(name = "remember_me", nullable = false)
    private boolean rememberMe;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "revoke_reason", length = 128)
    private String revokeReason;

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
    public UserSession(String platformId, UUID userId, String tokenHash, Instant expiresAt) {
        super(platformId);
        this.userId = userId;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }

    /**
     * 创建包含访问凭证和刷新凭证的登录会话。
     *
     * @param platformId 平台标识
     * @param userId 用户主键
     * @param accessTokenHash 访问令牌哈希
     * @param accessExpiresAt 访问令牌过期时间
     * @param refreshTokenHash 刷新令牌哈希
     * @param refreshExpiresAt 刷新令牌过期时间
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public UserSession(
            String platformId,
            UUID userId,
            String accessTokenHash,
            Instant accessExpiresAt,
            String refreshTokenHash,
            Instant refreshExpiresAt) {
        this(platformId, userId, accessTokenHash, accessExpiresAt, refreshTokenHash, refreshExpiresAt, false);
    }

    /**
     * 创建包含访问凭证、刷新凭证和记住我策略的登录会话。
     *
     * @param platformId 平台标识
     * @param userId 用户主键
     * @param accessTokenHash 访问令牌哈希
     * @param accessExpiresAt 访问令牌过期时间
     * @param refreshTokenHash 刷新令牌哈希
     * @param refreshExpiresAt 刷新令牌过期时间
     * @param rememberMe 是否使用持久化刷新会话
     * @author lvdaxianer@yeah.net
     * @date 2026-12-03
     */
    public UserSession(
            String platformId,
            UUID userId,
            String accessTokenHash,
            Instant accessExpiresAt,
            String refreshTokenHash,
            Instant refreshExpiresAt,
            boolean rememberMe) {
        super(platformId);
        this.userId = userId;
        this.tokenHash = accessTokenHash;
        this.expiresAt = accessExpiresAt;
        this.refreshTokenHash = refreshTokenHash;
        this.refreshExpiresAt = refreshExpiresAt;
        this.rememberMe = rememberMe;
    }

    /**
     * 撤销当前会话。
     *
     * @param revokedAt 撤销时间
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void revoke(Instant revokedAt) {
        revoke(revokedAt, DEFAULT_REVOKE_REASON);
    }

    /**
     * 按原因撤销当前会话。
     *
     * @param revokedAt 撤销时间
     * @param reason 撤销原因
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void revoke(Instant revokedAt, String reason) {
        this.revokedAt = revokedAt;
        this.revokeReason = reason;
    }

    /**
     * 轮换刷新令牌摘要和版本。
     *
     * @param refreshTokenHash 新刷新令牌哈希
     * @param refreshExpiresAt 新刷新令牌过期时间
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void rotateRefreshToken(String refreshTokenHash, Instant refreshExpiresAt) {
        this.refreshTokenHash = refreshTokenHash;
        this.refreshExpiresAt = refreshExpiresAt;
        this.refreshTokenVersion++;
    }

    /**
     * 轮换访问令牌摘要和过期时间。
     *
     * @param accessTokenHash 新访问令牌摘要
     * @param accessExpiresAt 新访问令牌过期时间
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void rotateAccessToken(String accessTokenHash, Instant accessExpiresAt) {
        this.tokenHash = accessTokenHash;
        this.expiresAt = accessExpiresAt;
    }

    /**
     * 清理当前刷新凭证引用。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void clearRefreshToken() {
        this.refreshTokenHash = null;
        this.refreshExpiresAt = null;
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
    public UUID getUserId() {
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
     * 返回访问令牌哈希。
     *
     * @return 访问令牌哈希
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getAccessTokenHash() {
        return tokenHash;
    }

    /**
     * 返回刷新令牌哈希。
     *
     * @return 刷新令牌哈希
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getRefreshTokenHash() {
        return refreshTokenHash;
    }

    /**
     * 返回刷新令牌过期时间。
     *
     * @return 刷新令牌过期时间
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public Instant getRefreshExpiresAt() {
        return refreshExpiresAt;
    }

    /**
     * 返回刷新令牌轮换版本。
     *
     * @return 刷新令牌轮换版本
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public long getRefreshTokenVersion() {
        return refreshTokenVersion;
    }

    /**
     * 返回是否启用记住我策略。
     *
     * @return 是否使用持久化刷新会话
     * @author lvdaxianer@yeah.net
     * @date 2026-12-03
     */
    public boolean isRememberMe() {
        return rememberMe;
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
     * 返回撤销原因。
     *
     * @return 撤销原因
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getRevokeReason() {
        return revokeReason;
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
