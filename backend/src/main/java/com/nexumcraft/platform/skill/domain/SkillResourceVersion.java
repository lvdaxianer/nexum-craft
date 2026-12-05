package com.nexumcraft.platform.skill.domain;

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
 * Skill 包的不可变版本，文件元数据创建后不可被新上传覆盖。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
@Entity
@Table(name = "skill_resource_versions", uniqueConstraints = {
    @UniqueConstraint(name = "uk_skill_resource_versions_resource_version",
            columnNames = {"skill_resource_id", "version"})
})
public class SkillResourceVersion extends BasePlatformEntity {
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "skill_resource_id", nullable = false)
    private SkillResource skillResource;
    @Column(nullable = false)
    private long version;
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
    @Enumerated(EnumType.STRING)
    @Column(name = "review_status", nullable = false, length = 32)
    private SkillReviewStatus reviewStatus;
    @Column(name = "review_comment", length = 500)
    private String reviewComment;
    @Column(name = "reviewed_by", length = 128)
    private String reviewedBy;
    @Column(name = "reviewed_at")
    private Instant reviewedAt;
    @Version
    @Column(name = "lock_version", nullable = false)
    private Long lockVersion;

    protected SkillResourceVersion() {
        super();
    }

    private SkillResourceVersion(SkillResource resource, long version, SkillResourceDraft draft) {
        super(resource == null ? null : resource.getPlatformId());
        if (resource == null || resource.getId() == null || version < 1) {
            throw new SkillDomainException(SkillErrorCode.INVALID_RESOURCE);
        }
        this.skillResource = resource;
        this.version = version;
        this.description = draft.description();
        this.tagsJson = draft.tagsJson();
        this.originalFilename = draft.originalFilename();
        this.objectKey = draft.objectKey();
        this.contentType = draft.contentType();
        this.fileSize = draft.fileSize();
        this.sha256 = draft.sha256();
        this.reviewStatus = SkillReviewStatus.PENDING;
        this.lockVersion = 0L;
    }

    /**
     * 创建待审核版本。
     *
     * @param resource 逻辑 Skill
     * @param version 递增版本号
     * @param draft 文件元数据
     * @return 新版本
     */
    public static SkillResourceVersion create(SkillResource resource, long version,
                                              SkillResourceDraft draft) {
        if (draft == null) {
            throw new SkillDomainException(SkillErrorCode.INVALID_RESOURCE);
        }
        return new SkillResourceVersion(resource, version, draft);
    }

    /**
     * 审核通过版本。
     *
     * @param reviewer 审核人
     */
    public void approve(String reviewer) {
        ensurePendingReview();
        if (reviewer == null || reviewer.isBlank()) {
            throw new SkillDomainException(SkillErrorCode.INVALID_RESOURCE);
        }
        reviewStatus = SkillReviewStatus.APPROVED;
        reviewComment = null;
        reviewedBy = reviewer;
        reviewedAt = Instant.now();
    }

    /**
     * 驳回版本。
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
        reviewedBy = null;
        reviewedAt = Instant.now();
    }

    /**
     * 校验版本已审核通过。
     */
    public void ensureApproved() {
        if (reviewStatus != SkillReviewStatus.APPROVED) {
            throw new SkillDomainException(SkillErrorCode.REVIEW_REQUIRED);
        }
    }

    /**
     * 校验调用方持有的版本锁仍然有效。
     *
     * @param expectedVersion 预期版本
     */
    public void ensureVersion(long expectedVersion) {
        if (lockVersion != expectedVersion) {
            throw new SkillDomainException(SkillErrorCode.VERSION_CONFLICT);
        }
    }

    private void ensurePendingReview() {
        if (reviewStatus != SkillReviewStatus.PENDING) {
            throw new SkillDomainException(SkillErrorCode.INVALID_STATE);
        }
    }

    public SkillResource getSkillResource() { return skillResource; }
    public long getVersion() { return version; }
    public String getDescription() { return description; }
    public String getTagsJson() { return tagsJson; }
    public String getOriginalFilename() { return originalFilename; }
    public String getObjectKey() { return objectKey; }
    public String getContentType() { return contentType; }
    public long getFileSize() { return fileSize; }
    public String getSha256() { return sha256; }
    public SkillReviewStatus getReviewStatus() { return reviewStatus; }
    public String getReviewComment() { return reviewComment; }
    public String getReviewedBy() { return reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }
    public Long getLockVersion() { return lockVersion; }
}
