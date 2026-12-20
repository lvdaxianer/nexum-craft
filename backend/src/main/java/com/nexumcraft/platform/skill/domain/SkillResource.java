package com.nexumcraft.platform.skill.domain;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

/**
 * 平台范围内的 Skill 资源聚合根。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
@Entity
@Table(name = "skill_resources")
public class SkillResource extends BasePlatformEntity {
    @Column(name = "owner_id")
    private UUID ownerId;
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
    @Column(name = "global_referenced", nullable = false)
    private boolean globalReferenced;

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
        globalReferenced = false;
    }

    private SkillResource(String platformId, UUID ownerId, SkillResourceDraft draft) {
        this(platformId, draft);
        if (ownerId == null) {
            throw new SkillDomainException(SkillErrorCode.INVALID_RESOURCE);
        }
        this.ownerId = ownerId;
        reviewStatus = SkillReviewStatus.APPROVED;
        reviewedBy = ownerId.toString();
        reviewedAt = Instant.now();
        enabled = true;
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
     * 创建个人上传后直接可用的 Skill 资源。
     *
     * @param platformId 平台标识
     * @param ownerId 个人资源所有者
     * @param draft 包和元数据
     * @return 个人 Skill 资源
     */
    public static SkillResource createPersonal(
            String platformId, UUID ownerId, SkillResourceDraft draft) {
        return new SkillResource(platformId, ownerId, draft);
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
     * 标记当前 Skill 已注册到 Runtime Global Registry。
     */
    public void referenceGlobal() {
        ensureGlobalReferenceAllowed();
        globalReferenced = true;
    }

    /**
     * 校验当前资源可以注册到 Runtime Global Registry。
     */
    public void ensureGlobalReferenceAllowed() {
        if (reviewStatus != SkillReviewStatus.APPROVED || !enabled || deleted) {
            throw new SkillDomainException(SkillErrorCode.GLOBAL_REFERENCE_NOT_ALLOWED);
        }
    }

    /**
     * 清除 Runtime Global Registry 引用；重复调用保持幂等。
     */
    public void clearGlobalReference() {
        globalReferenced = false;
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
     * 将逻辑资源当前投影切换到已审核版本，保留逻辑资源的启用和发布状态。
     *
     * @param resourceVersion 已审核版本
     */
    public void switchToVersion(SkillResourceVersion resourceVersion) {
        if (resourceVersion == null) {
            throw new SkillDomainException(SkillErrorCode.INVALID_RESOURCE);
        }
        resourceVersion.ensureApproved();
        applyDraft(new SkillResourceDraft(
                name, resourceVersion.getDescription(), resourceVersion.getTagsJson(),
                resourceVersion.getOriginalFilename(), resourceVersion.getObjectKey(),
                resourceVersion.getContentType(), resourceVersion.getFileSize(),
                resourceVersion.getSha256()));
        version = resourceVersion.getVersion();
        reviewStatus = resourceVersion.getReviewStatus();
        reviewComment = resourceVersion.getReviewComment();
        reviewedBy = resourceVersion.getReviewedBy();
        reviewedAt = resourceVersion.getReviewedAt();
    }

    /**
     * 校验资源可以删除。
     */
    public void ensureDeletable() {
        if (deleted || enabled || isPublic()) {
            throw new SkillDomainException(SkillErrorCode.DELETE_NOT_ALLOWED);
        }
    }

    /**
     * 标记资源为逻辑删除。
     *
     * <p>版本记录、对象文件和外部引用由生命周期策略保留。</p>
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public void delete() {
        ensureDeletable();
        deleted = true;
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
    public boolean isGlobalReferenced() { return globalReferenced; }
    public UUID getOwnerId() { return ownerId; }
    public boolean isPersonal() { return ownerId != null; }
}
