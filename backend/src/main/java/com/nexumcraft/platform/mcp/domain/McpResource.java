package com.nexumcraft.platform.mcp.domain;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Locale;

/**
 * 平台级 MCP 逻辑资源聚合根。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
@Entity
@Table(name = "mcp_resources")
public class McpResource extends BasePlatformEntity {
    @Column(nullable = false, length = 128)
    private String name;
    @Column(name = "normalized_name", nullable = false, length = 128)
    private String normalizedName;
    @Column(nullable = false, length = 500)
    private String description;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private McpTransportType transport;
    @Column(name = "current_version", nullable = false)
    private long currentVersion;
    @Version
    @Column(name = "resource_lock_version", nullable = false)
    private Long resourceLockVersion;
    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", nullable = false, length = 16)
    private McpReviewStatus reviewStatus;
    @Column(nullable = false)
    private boolean enabled;
    @Column(nullable = false)
    private boolean deleted;
    @Column(name = "review_comment", length = 500)
    private String reviewComment;
    @Column(name = "reviewed_by", length = 128)
    private String reviewedBy;
    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    protected McpResource() { super(); }

    private McpResource(String platformId, McpResourceDraft draft) {
        super(platformId);
        if (platformId == null || platformId.isBlank() || draft == null || draft.config() == null) {
            throw invalid();
        }
        String canonicalName = draft.config().name() == null ? "" : draft.config().name().strip();
        if (canonicalName.isBlank()) throw invalid();
        name = canonicalName;
        normalizedName = name.toLowerCase(Locale.ROOT);
        description = draft.config().description();
        transport = draft.config().transport();
        currentVersion = 1L;
        resourceLockVersion = 0L;
        reviewStatus = McpReviewStatus.PENDING;
        enabled = false;
        deleted = false;
    }

    /**
     * 创建平台范围内的待审核 MCP 资源。
     *
     * @param platformId 平台标识
     * @param draft 受控资源草稿
     * @return MCP 资源
     */
    public static McpResource create(String platformId, McpResourceDraft draft) {
        return new McpResource(platformId, draft);
    }

    /**
     * 审核通过资源并使当前版本可进入全局集合。
     *
     * @param reviewer 审核人
     */
    public void approve(String reviewer) {
        ensurePending();
        if (reviewer == null || reviewer.isBlank()) throw invalid();
        reviewStatus = McpReviewStatus.APPROVED;
        enabled = true;
        reviewComment = "";
        reviewedBy = reviewer.trim();
        reviewedAt = Instant.now();
    }

    /**
     * 驳回资源并确保其不进入全局集合。
     *
     * @param comment 驳回理由
     */
    public void reject(String comment) {
        ensurePending();
        if (comment == null || comment.isBlank()) throw invalid();
        reviewStatus = McpReviewStatus.REJECTED;
        enabled = false;
        reviewComment = comment.trim();
        reviewedAt = Instant.now();
    }

    /**
     * 启用已审核资源。
     */
    public void enable() {
        if (reviewStatus != McpReviewStatus.APPROVED && reviewStatus != McpReviewStatus.DISABLED) {
            throw new McpDomainException(ApiErrorCode.MCP_INVALID_STATE);
        }
        reviewStatus = McpReviewStatus.APPROVED;
        enabled = true;
    }

    /**
     * 停用资源并从全局集合移除。
     */
    public void disable() {
        if (reviewStatus == McpReviewStatus.PENDING || reviewStatus == McpReviewStatus.REJECTED) {
            throw new McpDomainException(ApiErrorCode.MCP_INVALID_STATE);
        }
        reviewStatus = McpReviewStatus.DISABLED;
        enabled = false;
    }

    /**
     * 逻辑删除资源，保留版本历史用于审计。
     */
    public void delete() {
        if (enabled || reviewStatus == McpReviewStatus.APPROVED) {
            throw new McpDomainException(ApiErrorCode.MCP_INVALID_STATE);
        }
        deleted = true;
    }

    /**
     * 切换逻辑资源的当前版本并回到待审核状态。
     *
     * @param version 新版本号
     */
    public void switchToPendingVersion(long version) {
        if (version <= currentVersion) throw invalid();
        currentVersion = version;
        deleted = false;
        reviewStatus = McpReviewStatus.PENDING;
        enabled = false;
        reviewComment = "";
        reviewedBy = "";
        reviewedAt = null;
    }

    /**
     * 校验客户端持有的资源锁版本。
     *
     * @param expected 预期锁版本
     */
    public void ensureLockVersion(long expected) {
        if (resourceLockVersion == null || resourceLockVersion != expected) {
            throw new McpDomainException(ApiErrorCode.MCP_VERSION_CONFLICT);
        }
    }

    private void ensurePending() {
        if (reviewStatus != McpReviewStatus.PENDING) {
            throw new McpDomainException(ApiErrorCode.MCP_INVALID_STATE);
        }
    }

    private McpDomainException invalid() {
        return new McpDomainException(ApiErrorCode.MCP_INVALID_RESOURCE);
    }

    public String getName() { return name; }
    public String getNormalizedName() { return normalizedName; }
    public String getDescription() { return description; }
    public McpTransportType getTransport() { return transport; }
    public long getCurrentVersion() { return currentVersion; }
    public Long getResourceLockVersion() { return resourceLockVersion; }
    public McpReviewStatus getReviewStatus() { return reviewStatus; }
    public boolean isEnabled() { return enabled; }
    public boolean isDeleted() { return deleted; }
    public String getReviewComment() { return reviewComment; }
    public String getReviewedBy() { return reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }
}
