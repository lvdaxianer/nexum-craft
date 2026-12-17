package com.nexumcraft.platform.auth.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * 已消费的密码加密 nonce，只持久化不可逆摘要。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
@Entity
@Table(name = "password_encryption_nonces")
public class PasswordEncryptionNonce {
    @Id
    @Column(name = "nonce_hash", nullable = false, length = 64)
    private String nonceHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /**
     * 提供给 JPA 的无参构造函数。
     */
    protected PasswordEncryptionNonce() {
    }

    /**
     * 创建 nonce 消费记录。
     *
     * @param nonceHash nonce 摘要
     * @param expiresAt 记录过期时间
     */
    public PasswordEncryptionNonce(String nonceHash, Instant expiresAt) {
        this(nonceHash, expiresAt, Instant.now());
    }

    /**
     * 创建带指定时间的 nonce 消费记录。
     *
     * @param nonceHash nonce 摘要
     * @param expiresAt 记录过期时间
     * @param createdAt 创建时间
     */
    public PasswordEncryptionNonce(String nonceHash, Instant expiresAt, Instant createdAt) {
        this.nonceHash = nonceHash;
        this.expiresAt = expiresAt;
        this.createdAt = createdAt;
    }

    /**
     * 返回 nonce 摘要。
     *
     * @return nonce 摘要
     */
    public String getNonceHash() {
        return nonceHash;
    }

    /**
     * 返回过期时间。
     *
     * @return 过期时间
     */
    public Instant getExpiresAt() {
        return expiresAt;
    }
}
