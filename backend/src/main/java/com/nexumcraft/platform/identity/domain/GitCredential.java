package com.nexumcraft.platform.identity.domain;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.UUID;

/** 当前平台用户可用于 Git 来源准备的个人凭据。 */
@Entity
@Table(name = "git_credentials")
public class GitCredential extends BasePlatformEntity {
    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "match_prefix", nullable = false, length = 512)
    private String matchPrefix;

    @Enumerated(EnumType.STRING)
    @Column(name = "credential_type", nullable = false, length = 16)
    private GitCredentialType type;

    @Column(nullable = false, length = 128)
    private String username;

    @Column(name = "secret_ciphertext", nullable = false, columnDefinition = "TEXT")
    private String secretCiphertext;

    @Column(name = "passphrase_ciphertext", columnDefinition = "TEXT")
    private String passphraseCiphertext;

    @Column(nullable = false)
    private boolean enabled;

    @Version
    @Column(nullable = false)
    private Long version;

    protected GitCredential() {
    }

    /**
     * 创建用户级 Git 凭据。
     *
     * @param platformId 平台标识
     * @param userId 用户标识
     * @param matchPrefix 规范化地址前缀
     * @param type 认证类型
     * @param username Git 账号
     * @param secretCiphertext 私钥或 Token 密文
     * @param passphraseCiphertext Passphrase 密文
     * @param enabled 是否启用
     */
    public GitCredential(
            String platformId, UUID userId, String matchPrefix, GitCredentialType type,
            String username, String secretCiphertext, String passphraseCiphertext, boolean enabled) {
        super(platformId);
        this.userId = userId;
        this.matchPrefix = matchPrefix;
        this.type = type;
        this.username = username;
        this.secretCiphertext = secretCiphertext;
        this.passphraseCiphertext = passphraseCiphertext;
        this.enabled = enabled;
        this.version = 0L;
    }

    /** 更新非敏感配置和可选密文。 */
    public void update(
            String matchPrefix, GitCredentialType type, String username,
            String secretCiphertext, String passphraseCiphertext, boolean enabled) {
        this.matchPrefix = matchPrefix;
        this.type = type;
        this.username = username;
        if (secretCiphertext != null) this.secretCiphertext = secretCiphertext;
        this.passphraseCiphertext = passphraseCiphertext;
        this.enabled = enabled;
    }

    public void changeEnabled(boolean enabled) { this.enabled = enabled; }
    public UUID getUserId() { return userId; }
    public String getMatchPrefix() { return matchPrefix; }
    public GitCredentialType getType() { return type; }
    public String getUsername() { return username; }
    public String getSecretCiphertext() { return secretCiphertext; }
    public String getPassphraseCiphertext() { return passphraseCiphertext; }
    public boolean isEnabled() { return enabled; }
}
