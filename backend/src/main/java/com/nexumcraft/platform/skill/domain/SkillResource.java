package com.nexumcraft.platform.skill.domain;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.Instant;

/**
 * 平台范围内的 Skill 资源聚合根。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
@Entity
@Table(name = "skill_resources", uniqueConstraints = {
    @UniqueConstraint(name = "uk_skill_resources_platform_normalized_name",
            columnNames = {"platform_id", "normalized_name"})
})
public class SkillResource extends BasePlatformEntity {
    @Column(nullable = false, length = 128)
    private String name;
    @Column(name = "normalized_name", nullable = false, length = 128)
    private String normalizedName;
    @Column(nullable = false, length = 500)
    private String description;
    @Column(name = "tags_json", nullable = false, columnDefinition = "TEXT")
    private String tagsJson;
    @Column(name = "original_filename", nullable = false, length = 255)
    private String originalFilename;
    @Column(name = "object_key", nullable = false, length = 512)
    private String objectKey;
    @Column(name = "content_type", nullable = false, length = 128)
    private String contentType;
    @Column(name = "file_size", nullable = false)
    private long fileSize;
    @Column(nullable = false, length = 128)
    private String sha256;
    @Column(name = "resource_version", nullable = false)
    private long version;
    @Version
    @Column(name = "lock_version", nullable = false)
    private Long lockVersion;
    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", nullable = false, length = 32)
    private SkillReviewStatus reviewStatus;
    @Column(name = "review_comment", length = 500)
    private String reviewComment;
    @Column(name = "reviewed_by", length = 128)
    private String reviewedBy;
    @Column(name = "reviewed_at")
    private Instant reviewedAt;
    @Column(nullable = false)
    private boolean enabled;
    @Enumerated(EnumType.STRING)
    @Column(name = "publication_status", nullable = false, length = 32)
    private SkillPublicationStatus publicationStatus;
    @Column(nullable = false)
    private boolean deleted;

    protected SkillResource() {
        super();
    }

    private SkillResource(String platformId, SkillResourceDraft draft) {
        super(platformId);
        if (platformId == null || platformId.isBlank()) {
            throw new SkillDomainException(SkillErrorCode.INVALID_RESOURCE);
        }
        applyDraft(draft);
        version = 1L;
        lockVersion = 0L;
        reviewStatus = SkillReviewStatus.PENDING;
        publicationStatus = SkillPublicationStatus.OFFLINE;
        deleted = false;
    }

    /**
     * 创建待审核、停用、下架的 Skill 资源。
     *
     * @param platformId 平台标识
     * @param draft 包和元数据
     * @return 新资源
     */
    public static SkillResource create(String platformId, SkillResourceDraft draft) {
        return new SkillResource(platformId, draft);
    }

    /**
     * 审核通过资源。
     *
     * @param reviewer 审核人
     */
    public void approve(String reviewer) {
        ensurePendingReview();
        if (reviewer == null || reviewer.isBlank()) {
            throw new SkillDomainException(SkillErrorCode.INVALID_RESOURCE);
        }
        reviewStatus = SkillReviewStatus.APPROVED;
        reviewedBy = reviewer;
        reviewComment = null;
        reviewedAt = Instant.now();
    }

    /**
     * 驳回资源并强制停用、下架。
     *
     * @param comment 驳回原因
     */
    public void reject(String comment) {
        ensurePendingReview();
        if (comment == null || comment.isBlank()) {
            throw new SkillDomainException(SkillErrorCode.INVALID_RESOURCE);
        }
        reviewStatus = SkillReviewStatus.REJECTED;
        reviewComment = comment.trim();
        reviewedAt = Instant.now();
        enabled = false;
        publicationStatus = SkillPublicationStatus.OFFLINE;
    }

    /**
     * 启用已审核通过的资源。
     */
    public void enable() {
        ensureApproved();
        enabled = true;
    }

    /**
     * 发布已审核且已启用的资源。
     */
    public void publish() {
        ensureApproved();
        if (!enabled) {
            throw new SkillDomainException(SkillErrorCode.INVALID_STATE);
        }
        publicationStatus = SkillPublicationStatus.PUBLIC;
    }

    /**
     * 下架资源但保留启用状态，供管理员稍后重新发布。
     */
    public void unpublish() {
        publicationStatus = SkillPublicationStatus.OFFLINE;
    }

    /**
     * 停用资源并自动下架。
     */
    public void disable() {
        enabled = false;
        publicationStatus = SkillPublicationStatus.OFFLINE;
    }

    /**
     * 用新包替换未启用资源并重置审核状态。
     *
     * @param draft 新包和元数据
     */
    public void replace(SkillResourceDraft draft) {
        if (enabled) {
            throw new SkillDomainException(SkillErrorCode.ENABLED_NAME_CONFLICT);
        }
        applyDraft(draft);
        version++;
        reviewStatus = SkillReviewStatus.PENDING;
        reviewComment = null;
        reviewedBy = null;
        reviewedAt = null;
        enabled = false;
        publicationStatus = SkillPublicationStatus.OFFLINE;
    }

    /**
     * 获取资源当前状态快照，用于跨文件与数据库边界失败时恢复内存状态。
     *
     * @return 当前状态快照
     */
    public SkillResourceSnapshot snapshot() {
        return new SkillResourceSnapshot(
                new SkillResourceDraft(name, description, tagsJson, originalFilename, objectKey,
                        contentType, fileSize, sha256),
                version, lockVersion, reviewStatus, reviewComment, reviewedBy, reviewedAt,
                enabled, publicationStatus, deleted);
    }

    /**
     * 恢复资源状态快照。
     *
     * @param snapshot 待恢复快照
     */
    public void restore(SkillResourceSnapshot snapshot) {
        applyDraft(snapshot.draft());
        version = snapshot.version();
        lockVersion = snapshot.lockVersion();
        reviewStatus = snapshot.reviewStatus();
        reviewComment = snapshot.reviewComment();
        reviewedBy = snapshot.reviewedBy();
        reviewedAt = snapshot.reviewedAt();
        enabled = snapshot.enabled();
        publicationStatus = snapshot.publicationStatus();
        deleted = snapshot.deleted();
    }

    /**
     * 校验资源可以删除。
     */
    public void ensureDeletable() {
        if (enabled || isPublic()) {
            throw new SkillDomainException(SkillErrorCode.DELETE_NOT_ALLOWED);
        }
    }

    /**
     * 校验调用方持有的版本仍然有效。
     *
     * @param expectedVersion 调用方版本
     */
    public void ensureVersion(long expectedVersion) {
        if (lockVersion != expectedVersion) {
            throw new SkillDomainException(SkillErrorCode.VERSION_CONFLICT);
        }
    }

    private void applyDraft(SkillResourceDraft draft) {
        SkillName skillName = new SkillName(draft.name());
        name = skillName.value();
        normalizedName = skillName.normalized();
        description = draft.description();
        tagsJson = draft.tagsJson();
        originalFilename = draft.originalFilename();
        objectKey = draft.objectKey();
        contentType = draft.contentType();
        fileSize = draft.fileSize();
        sha256 = draft.sha256();
    }

    private void ensurePendingReview() {
        if (reviewStatus != SkillReviewStatus.PENDING) {
            throw new SkillDomainException(SkillErrorCode.INVALID_STATE);
        }
    }

    private void ensureApproved() {
        if (reviewStatus != SkillReviewStatus.APPROVED) {
            throw new SkillDomainException(SkillErrorCode.REVIEW_REQUIRED);
        }
    }

    public String getName() { return name; }
    public String getNormalizedName() { return normalizedName; }
    public String getDescription() { return description; }
    public String getTagsJson() { return tagsJson; }
    public String getOriginalFilename() { return originalFilename; }
    public String getObjectKey() { return objectKey; }
    public String getContentType() { return contentType; }
    public long getFileSize() { return fileSize; }
    public String getSha256() { return sha256; }
    public long getVersion() { return version; }
    public Long getLockVersion() { return lockVersion; }
    public SkillReviewStatus getReviewStatus() { return reviewStatus; }
    public String getReviewComment() { return reviewComment; }
    public String getReviewedBy() { return reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }
    public boolean isEnabled() { return enabled; }
    public SkillPublicationStatus getPublicationStatus() { return publicationStatus; }
    public boolean isPublic() { return publicationStatus == SkillPublicationStatus.PUBLIC; }
    public boolean isDeleted() { return deleted; }
}
