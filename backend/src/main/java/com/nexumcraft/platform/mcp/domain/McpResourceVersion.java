package com.nexumcraft.platform.mcp.domain;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.Instant;

/**
 * MCP 配置的不可变版本记录。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
@Entity
@Table(name = "mcp_resource_versions", uniqueConstraints = {
        @UniqueConstraint(name = "uk_mcp_resource_versions_resource_version",
                columnNames = {"mcp_resource_id", "version"})
})
public class McpResourceVersion extends BasePlatformEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mcp_resource_id", nullable = false)
    private McpResource resource;
    @Column(nullable = false)
    private long version;
    @Column(name = "original_filename", nullable = false, length = 255)
    private String originalFilename;
    @Column(name = "content_type", nullable = false, length = 128)
    private String contentType;
    @Column(name = "file_size", nullable = false)
    private long fileSize;
    @Column(nullable = false, length = 128)
    private String sha256;
    @Column(name = "config_json", nullable = false, columnDefinition = "TEXT")
    private String configJson;
    @Column(nullable = false)
    private boolean current;
    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", nullable = false, length = 16)
    private McpReviewStatus reviewStatus;
    @Column(name = "review_comment", length = 500)
    private String reviewComment;
    @Column(name = "reviewed_by", length = 128)
    private String reviewedBy;
    @Column(name = "reviewed_at")
    private Instant reviewedAt;
    @Version
    @Column(name = "lock_version", nullable = false)
    private Long lockVersion;

    protected McpResourceVersion() { super(); }

    private McpResourceVersion(McpResource resource, long version, McpResourceDraft draft) {
        super(resource == null ? null : resource.getPlatformId());
        if (resource == null || version < 1 || draft == null) throw invalid();
        this.resource = resource;
        this.version = version;
        originalFilename = draft.originalFilename();
        contentType = draft.contentType();
        fileSize = draft.fileSize();
        sha256 = draft.sha256();
        configJson = draft.configJson();
        current = true;
        reviewStatus = McpReviewStatus.PENDING;
        lockVersion = 0L;
    }

    /**
     * 创建不可变待审核版本。
     *
     * @param resource 所属逻辑资源
     * @param version 递增版本号
     * @param draft 版本草稿
     * @return MCP 版本
     */
    public static McpResourceVersion create(McpResource resource, long version, McpResourceDraft draft) {
        return new McpResourceVersion(resource, version, draft);
    }

    /**
     * 标记旧版本不再是当前版本。
     */
    public void clearCurrent() { current = false; }

    /**
     * 审核通过版本并写入审计字段。
     *
     * @param reviewer 审核人
     */
    public void approve(String reviewer) {
        if (reviewStatus != McpReviewStatus.PENDING || reviewer == null || reviewer.isBlank()) {
            throw new McpDomainException(ApiErrorCode.MCP_INVALID_STATE);
        }
        reviewStatus = McpReviewStatus.APPROVED;
        reviewedBy = reviewer.trim();
        reviewedAt = Instant.now();
    }

    /**
     * 驳回版本并记录安全审核意见。
     *
     * @param comment 驳回原因
     */
    public void reject(String comment) {
        if (reviewStatus != McpReviewStatus.PENDING || comment == null || comment.isBlank()) {
            throw new McpDomainException(ApiErrorCode.MCP_INVALID_STATE);
        }
        reviewStatus = McpReviewStatus.REJECTED;
        reviewedBy = "";
        reviewComment = comment.trim();
        reviewedAt = Instant.now();
    }

    private McpDomainException invalid() {
        return new McpDomainException(ApiErrorCode.MCP_INVALID_RESOURCE);
    }

    public McpResource getResource() { return resource; }
    public long getVersion() { return version; }
    public String getOriginalFilename() { return originalFilename; }
    public String getContentType() { return contentType; }
    public long getFileSize() { return fileSize; }
    public String getSha256() { return sha256; }
    public String getConfigJson() { return configJson; }
    public boolean isCurrent() { return current; }
    public McpReviewStatus getReviewStatus() { return reviewStatus; }
    public String getReviewComment() { return reviewComment; }
    public String getReviewedBy() { return reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }
    public Long getLockVersion() { return lockVersion; }
}
