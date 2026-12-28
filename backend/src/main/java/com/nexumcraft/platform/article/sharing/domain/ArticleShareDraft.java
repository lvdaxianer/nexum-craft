package com.nexumcraft.platform.article.sharing.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * 文章分享创建所需的语义化输入，避免调用方依赖长位置参数列表。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
public final class ArticleShareDraft {
    private final String platformId;
    private final ArticleShareScopeType scopeType;
    private final UUID scopeId;
    private final UUID workspaceId;
    private final String sourcePath;
    private final String title;
    private final String contentSnapshot;
    private final String contentHash;
    private final String fileName;
    private final String contentType;
    private final String previewKind;
    private final String contentEncoding;
    private final Long fileSize;
    private final String tokenDigest;
    private final String tokenCiphertext;
    private final Instant expiresAt;
    private final UUID actorId;
    private final String idempotencyKey;

    private ArticleShareDraft(Builder builder) {
        this.platformId = builder.platformId;
        this.scopeType = builder.scopeType;
        this.scopeId = builder.scopeId;
        this.workspaceId = builder.workspaceId;
        this.sourcePath = builder.sourcePath;
        this.title = builder.title;
        this.contentSnapshot = builder.contentSnapshot;
        this.contentHash = builder.contentHash;
        this.fileName = builder.fileName;
        this.contentType = builder.contentType;
        this.previewKind = builder.previewKind;
        this.contentEncoding = builder.contentEncoding;
        this.fileSize = builder.fileSize;
        this.tokenDigest = builder.tokenDigest;
        this.tokenCiphertext = builder.tokenCiphertext;
        this.expiresAt = builder.expiresAt;
        this.actorId = builder.actorId;
        this.idempotencyKey = builder.idempotencyKey;
    }

    /** 返回分享创建 Builder。 */
    public static Builder builder() {
        return new Builder();
    }

    /** 返回平台标识。 */
    public String getPlatformId() { return platformId; }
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
    /** 返回发布时的正文快照。 */
    public String getContentSnapshot() { return contentSnapshot; }
    /** 返回正文摘要。 */
    public String getContentHash() { return contentHash; }
    /** 返回文件名。 */
    public String getFileName() { return fileName; }
    /** 返回文件媒体类型。 */
    public String getContentType() { return contentType; }
    /** 返回公开页预览模式。 */
    public String getPreviewKind() { return previewKind; }
    /** 返回快照内容编码。 */
    public String getContentEncoding() { return contentEncoding; }
    /** 返回文件原始字节数。 */
    public Long getFileSize() { return fileSize; }
    /** 返回令牌摘要。 */
    public String getTokenDigest() { return tokenDigest; }
    /** 返回令牌密文。 */
    public String getTokenCiphertext() { return tokenCiphertext; }
    /** 返回过期时间。 */
    public Instant getExpiresAt() { return expiresAt; }
    /** 返回创建者标识。 */
    public UUID getActorId() { return actorId; }
    /** 返回幂等键。 */
    public String getIdempotencyKey() { return idempotencyKey; }

    /**
     * 文章分享创建参数 Builder。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-28
     */
    public static final class Builder {
        private String platformId;
        private ArticleShareScopeType scopeType;
        private UUID scopeId;
        private UUID workspaceId;
        private String sourcePath;
        private String title;
        private String contentSnapshot;
        private String contentHash;
        private String fileName;
        private String contentType;
        private String previewKind;
        private String contentEncoding;
        private Long fileSize;
        private String tokenDigest;
        private String tokenCiphertext;
        private Instant expiresAt;
        private UUID actorId;
        private String idempotencyKey;

        /** 设置平台标识。 */
        public Builder platformId(String value) { platformId = value; return this; }
        /** 设置分享作用域类型。 */
        public Builder scopeType(ArticleShareScopeType value) { scopeType = value; return this; }
        /** 设置分享作用域标识。 */
        public Builder scopeId(UUID value) { scopeId = value; return this; }
        /** 设置工作区标识。 */
        public Builder workspaceId(UUID value) { workspaceId = value; return this; }
        /** 设置源文件相对路径。 */
        public Builder sourcePath(String value) { sourcePath = value; return this; }
        /** 设置文章标题。 */
        public Builder title(String value) { title = value; return this; }
        /** 设置发布时的正文快照。 */
        public Builder contentSnapshot(String value) { contentSnapshot = value; return this; }
        /** 设置正文摘要。 */
        public Builder contentHash(String value) { contentHash = value; return this; }
        /** 设置文件名。 */
        public Builder fileName(String value) { fileName = value; return this; }
        /** 设置文件媒体类型。 */
        public Builder contentType(String value) { contentType = value; return this; }
        /** 设置公开页预览模式。 */
        public Builder previewKind(String value) { previewKind = value; return this; }
        /** 设置快照内容编码。 */
        public Builder contentEncoding(String value) { contentEncoding = value; return this; }
        /** 设置文件原始字节数。 */
        public Builder fileSize(long value) { fileSize = value; return this; }
        /** 设置令牌摘要。 */
        public Builder tokenDigest(String value) { tokenDigest = value; return this; }
        /** 设置令牌密文。 */
        public Builder tokenCiphertext(String value) { tokenCiphertext = value; return this; }
        /** 设置过期时间。 */
        public Builder expiresAt(Instant value) { expiresAt = value; return this; }
        /** 设置创建者标识。 */
        public Builder actorId(UUID value) { actorId = value; return this; }
        /** 设置幂等键。 */
        public Builder idempotencyKey(String value) { idempotencyKey = value; return this; }
        /** 构造文章分享创建输入。 */
        public ArticleShareDraft build() { return new ArticleShareDraft(this); }
    }
}
