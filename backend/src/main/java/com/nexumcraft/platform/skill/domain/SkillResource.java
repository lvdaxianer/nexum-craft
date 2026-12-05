package com.nexumcraft.platform.skill.domain;

/**
 * 平台范围内的 Skill 资源聚合根。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public class SkillResource {
    private final String platformId;
    private String name;
    private String normalizedName;
    private String description;
    private String tagsJson;
    private String originalFilename;
    private String objectKey;
    private String contentType;
    private long fileSize;
    private String sha256;
    private long version;
    private long lockVersion;
    private SkillReviewStatus reviewStatus;
    private String reviewComment;
    private String reviewedBy;
    private boolean enabled;
    private boolean publicResource;

    private SkillResource(String platformId, SkillResourceDraft draft) {
        if (platformId == null || platformId.isBlank()) {
            throw new SkillDomainException(SkillErrorCode.INVALID_RESOURCE);
        }
        this.platformId = platformId;
        applyDraft(draft);
        version = 1L;
        lockVersion = 0L;
        reviewStatus = SkillReviewStatus.PENDING;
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
        enabled = false;
        publicResource = false;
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
        publicResource = true;
    }

    /**
     * 停用资源并自动下架。
     */
    public void disable() {
        enabled = false;
        publicResource = false;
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
        enabled = false;
        publicResource = false;
    }

    /**
     * 校验资源可以删除。
     */
    public void ensureDeletable() {
        if (enabled || publicResource) {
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

    public String getPlatformId() { return platformId; }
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
    public long getLockVersion() { return lockVersion; }
    public SkillReviewStatus getReviewStatus() { return reviewStatus; }
    public String getReviewComment() { return reviewComment; }
    public String getReviewedBy() { return reviewedBy; }
    public boolean isEnabled() { return enabled; }
    public boolean isPublic() { return publicResource; }
}
