package com.nexumcraft.platform.prompt.domain;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import com.nexumcraft.platform.prompt.service.PromptDomainException;
import com.nexumcraft.platform.skill.domain.SkillPublicationStatus;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.Locale;

/**
 * 平台范围内的 Prompt 逻辑资源。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-10
 */
@Entity
@Table(name = "prompt_resources")
public class PromptResource extends BasePlatformEntity {
    @Column(nullable = false, length = 128)
    private String name;
    @Column(name = "normalized_name", nullable = false, length = 128)
    private String normalizedName;
    @Column(nullable = false, length = 500)
    private String description;
    @Column(name = "tags_json", nullable = false, columnDefinition = "TEXT")
    private String tagsJson;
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
    @Column(name = "current_version", nullable = false)
    private int currentVersion;
    @Version
    @Column(name = "lock_version", nullable = false)
    private Long lockVersion;
    @Column(nullable = false)
    private boolean deleted;

    protected PromptResource() {
        super();
    }

    private PromptResource(String platformId, String name, String description, String tagsJson) {
        super(platformId);
        applyName(name);
        this.description = description == null ? "" : description.trim();
        this.tagsJson = tagsJson == null ? "[]" : tagsJson;
        this.reviewStatus = SkillReviewStatus.PENDING;
        this.publicationStatus = SkillPublicationStatus.OFFLINE;
        this.currentVersion = 1;
        this.lockVersion = 0L;
        this.deleted = false;
    }

    /**
     * 创建待审核、停用、下架的 Prompt 资源。
     *
     * @param platformId 平台标识
     * @param name 展示名称
     * @param description 描述
     * @param tagsJson 标签 JSON
     * @return Prompt 资源
     */
    public static PromptResource create(String platformId, String name, String description,
                                        String tagsJson) {
        if (platformId == null || platformId.isBlank()) {
            throw new PromptDomainException(ApiErrorCode.PROMPT_INVALID_RESOURCE);
        }
        return new PromptResource(platformId, name, description, tagsJson);
    }

    /** 审核通过 Prompt。 */
    public void approve(String reviewer) {
        ensurePendingReview();
        if (reviewer == null || reviewer.isBlank()) {
            throw new PromptDomainException(ApiErrorCode.PROMPT_INVALID_RESOURCE);
        }
        reviewStatus = SkillReviewStatus.APPROVED;
        reviewedBy = reviewer;
        reviewComment = null;
        reviewedAt = Instant.now();
    }

    /** 驳回 Prompt 并强制停用下架。 */
    public void reject(String comment) {
        ensurePendingReview();
        reviewStatus = SkillReviewStatus.REJECTED;
        reviewComment = comment == null || comment.isBlank() ? null : comment.trim();
        reviewedAt = Instant.now();
        enabled = false;
        publicationStatus = SkillPublicationStatus.OFFLINE;
    }

    /** 启用已审核 Prompt。 */
    public void enable() {
        ensureApproved();
        enabled = true;
    }

    /** 发布已审核且已启用 Prompt。 */
    public void publish() {
        ensureApproved();
        if (!enabled) {
            throw new PromptDomainException(ApiErrorCode.PROMPT_INVALID_STATE);
        }
        publicationStatus = SkillPublicationStatus.PUBLIC;
    }

    /** 下架 Prompt，保留启用状态供后续重新发布。 */
    public void unpublish() {
        publicationStatus = SkillPublicationStatus.OFFLINE;
    }

    /** 停用 Prompt 并自动下架。 */
    public void disable() {
        enabled = false;
        publicationStatus = SkillPublicationStatus.OFFLINE;
    }

    /** 逻辑删除已停用且已下架的 Prompt，保留版本与项目快照引用。 */
    public void delete() {
        if (deleted || enabled || isPublic()) {
            throw new PromptDomainException(ApiErrorCode.PROMPT_INVALID_STATE);
        }
        deleted = true;
    }

    /** 修改草稿并进入新的待审核版本状态。 */
    public void updateDraft(String name, String description, String tagsJson) {
        applyName(name);
        this.description = description == null ? "" : description.trim();
        this.tagsJson = tagsJson == null ? "[]" : tagsJson;
        currentVersion += 1;
        reviewStatus = SkillReviewStatus.PENDING;
        reviewComment = null;
        reviewedBy = null;
        reviewedAt = null;
        enabled = false;
        publicationStatus = SkillPublicationStatus.OFFLINE;
    }

    private void applyName(String value) {
        if (value == null || value.isBlank() || value.trim().length() > 128) {
            throw new PromptDomainException(ApiErrorCode.PROMPT_INVALID_RESOURCE);
        }
        name = value.trim();
        normalizedName = name.toLowerCase(Locale.ROOT);
    }

    private void ensurePendingReview() {
        if (reviewStatus != SkillReviewStatus.PENDING) {
            throw new PromptDomainException(ApiErrorCode.PROMPT_INVALID_STATE);
        }
    }

    private void ensureApproved() {
        if (reviewStatus != SkillReviewStatus.APPROVED) {
            throw new PromptDomainException(ApiErrorCode.PROMPT_REVIEW_REQUIRED);
        }
    }

    public String getName() { return name; }
    public String getNormalizedName() { return normalizedName; }
    public String getDescription() { return description; }
    public String getTagsJson() { return tagsJson; }
    public SkillReviewStatus getReviewStatus() { return reviewStatus; }
    public String getReviewComment() { return reviewComment; }
    public String getReviewedBy() { return reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }
    public boolean isEnabled() { return enabled; }
    public SkillPublicationStatus getPublicationStatus() { return publicationStatus; }
    public boolean isPublic() { return publicationStatus == SkillPublicationStatus.PUBLIC; }
    public int getCurrentVersion() { return currentVersion; }
    public Long getLockVersion() { return lockVersion; }
    public boolean isDeleted() { return deleted; }
}
