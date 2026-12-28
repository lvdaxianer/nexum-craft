package com.nexumcraft.platform.article.sharing.domain;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * 一次文章公开分享的不可变 Markdown 快照。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
@Entity
@Table(name = "article_shares")
public class ArticleShare extends BasePlatformEntity {
    @Enumerated(EnumType.STRING)
    @Column(name = "scope_type", nullable = false, length = 32)
    private ArticleShareScopeType scopeType;

    @Column(name = "scope_id", nullable = false)
    private UUID scopeId;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "source_path", nullable = false, length = 512)
    private String sourcePath;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(name = "content_snapshot", nullable = false, columnDefinition = "TEXT")
    private String contentSnapshot;

    @Column(name = "content_hash", nullable = false, length = 128)
    private String contentHash;

    @Column(name = "token_digest", nullable = false, length = 128)
    private String tokenDigest;

    @Column(name = "token_ciphertext", columnDefinition = "TEXT")
    private String tokenCiphertext;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "actor_id", nullable = false)
    private UUID actorId;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ArticleShareStatus status;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected ArticleShare() {
    }

    private ArticleShare(ArticleShareDraft draft) {
        super(requireText(draft.getPlatformId(), 128, "平台标识无效"));
        this.scopeType = require(draft.getScopeType(), "分享作用域无效");
        this.scopeId = require(draft.getScopeId(), "分享作用域标识无效");
        this.workspaceId = require(draft.getWorkspaceId(), "工作区标识无效");
        this.sourcePath = requireText(draft.getSourcePath(), 512, "源文件路径无效");
        this.title = requireText(draft.getTitle(), 255, "文章标题无效");
        this.contentSnapshot = requireContent(draft.getContentSnapshot());
        this.contentHash = requireText(draft.getContentHash(), 128, "文章摘要无效");
        this.tokenDigest = requireText(draft.getTokenDigest(), 128, "分享令牌摘要无效");
        this.tokenCiphertext = draft.getTokenCiphertext();
        this.expiresAt = require(draft.getExpiresAt(), "分享过期时间无效");
        this.actorId = require(draft.getActorId(), "操作者标识无效");
        this.idempotencyKey = requireText(draft.getIdempotencyKey(), 128, "幂等键无效");
        this.status = ArticleShareStatus.ACTIVE;
    }

    /**
     * 创建一个只保存令牌摘要和正文快照的分享记录。
     *
     * @param draft 分享创建输入
     * @return 新的文章分享记录
     * @author lvdaxianer@yeah.net
     * @date 2026-12-28
     */
    public static ArticleShare create(ArticleShareDraft draft) {
        return new ArticleShare(require(draft, "分享创建参数无效"));
    }

    /**
     * 撤销分享链接；撤销后不可恢复。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-28
     */
    public void revoke() {
        if (status == ArticleShareStatus.REVOKED) return;
        status = ArticleShareStatus.REVOKED;
        revokedAt = Instant.now();
    }

    /**
     * 判断匿名公开页在指定时间是否仍可访问。
     *
     * @param at 待判断的时间
     * @return 当前时间点是否允许访问
     * @author lvdaxianer@yeah.net
     * @date 2026-12-28
     */
    public boolean isAccessibleAt(Instant at) {
        return at != null && status == ArticleShareStatus.ACTIVE && at.isBefore(expiresAt);
    }

    private static <T> T require(T value, String message) {
        if (value == null) throw new IllegalArgumentException(message);
        return value;
    }

    private static String requireText(String value, int maxLength, String message) {
        if (value == null || value.isBlank() || value.trim().length() > maxLength) {
            throw new IllegalArgumentException(message);
        }
        return value.trim();
    }

    private static String requireContent(String value) {
        if (value == null) throw new IllegalArgumentException("文章快照无效");
        return value;
    }

    /** 返回分享作用域类型。 */
    public ArticleShareScopeType getScopeType() { return scopeType; }
    /** 返回分享作用域标识。 */
    public UUID getScopeId() { return scopeId; }
    /** 返回工作区标识。 */
    public UUID getWorkspaceId() { return workspaceId; }
    /** 返回源文件相对路径。 */
    public String getSourcePath() { return sourcePath; }
    /** 返回文章标题。 */
    public String getTitle() { return title; }
    /** 返回正文快照。 */
    public String getContentSnapshot() { return contentSnapshot; }
    /** 返回正文摘要。 */
    public String getContentHash() { return contentHash; }
    /** 返回令牌摘要。 */
    public String getTokenDigest() { return tokenDigest; }
    /** 返回令牌密文；历史记录可能没有密文。 */
    public Optional<String> getTokenCiphertext() { return Optional.ofNullable(tokenCiphertext); }
    /** 返回过期时间。 */
    public Instant getExpiresAt() { return expiresAt; }
    /** 返回创建者标识。 */
    public UUID getActorId() { return actorId; }
    /** 返回幂等键。 */
    public String getIdempotencyKey() { return idempotencyKey; }
    /** 返回分享状态。 */
    public ArticleShareStatus getStatus() { return status; }
    /** 返回是否已撤销。 */
    public boolean isRevoked() { return status == ArticleShareStatus.REVOKED; }
    /** 返回撤销时间；未撤销时为空。 */
    public Optional<Instant> getRevokedAt() { return Optional.ofNullable(revokedAt); }
}
