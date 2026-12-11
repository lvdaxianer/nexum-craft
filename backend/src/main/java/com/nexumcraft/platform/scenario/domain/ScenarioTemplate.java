package com.nexumcraft.platform.scenario.domain;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import com.nexumcraft.platform.scenario.service.ScenarioTemplateDomainException;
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
import java.util.UUID;

/** 平台范围内的场景模板聚合根。 */
@Entity
@Table(name = "scenario_templates")
public class ScenarioTemplate extends BasePlatformEntity {
    private static final int MIN_PUBLISHED_VERSION = 1;

    @Column(nullable = false, length = 128)
    private String name;
    @Column(name = "normalized_name", nullable = false, length = 128)
    private String normalizedName;
    @Column(nullable = false, length = 32)
    private String icon;
    @Column(nullable = false, length = 500)
    private String description;
    @Column(name = "prompt_id", nullable = false)
    private UUID promptId;
    @Column(name = "prompt_version_id", nullable = false)
    private UUID promptVersionId;
    @Column(name = "prompt_snapshot", nullable = false, columnDefinition = "TEXT")
    private String promptSnapshot;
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
    @Version
    @Column(name = "lock_version", nullable = false)
    private Long lockVersion;
    @Column(nullable = false)
    private boolean deleted;

    @Column(name = "published_version", nullable = false)
    private int publishedVersion;

    protected ScenarioTemplate() {
        super();
    }

    private ScenarioTemplate(String platformId, String name, String icon, String description,
                             UUID promptId, UUID promptVersionId, String promptSnapshot) {
        super(platformId);
        if (platformId == null || platformId.isBlank() || name == null || name.isBlank()
                || promptId == null || promptVersionId == null
                || promptSnapshot == null || promptSnapshot.isBlank()) {
            throw new ScenarioTemplateDomainException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE);
        }
        this.name = name.trim();
        this.normalizedName = this.name.toLowerCase(Locale.ROOT);
        this.icon = icon == null || icon.isBlank() ? "🧩" : icon.trim();
        this.description = description == null ? "" : description.trim();
        this.promptId = promptId;
        this.promptVersionId = promptVersionId;
        this.promptSnapshot = promptSnapshot;
        this.reviewStatus = SkillReviewStatus.PENDING;
        this.publicationStatus = SkillPublicationStatus.OFFLINE;
        this.lockVersion = 0L;
        this.deleted = false;
        this.publishedVersion = 0;
    }

    /** 创建待审核、停用、下架的场景模板。 */
    public static ScenarioTemplate create(String platformId, String name, String icon,
                                          String description, UUID promptId, UUID promptVersionId,
                                          String promptSnapshot) {
        return new ScenarioTemplate(platformId, name, icon, description, promptId,
                promptVersionId, promptSnapshot);
    }

    /** 审核通过模板。 */
    public void approve(String reviewer) {
        ensurePendingReview();
        if (reviewer == null || reviewer.isBlank()) {
            throw new ScenarioTemplateDomainException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE);
        }
        reviewStatus = SkillReviewStatus.APPROVED;
        reviewedBy = reviewer;
        reviewComment = null;
        reviewedAt = Instant.now();
    }

    /** 驳回模板并强制停用下架。 */
    public void reject(String comment) {
        ensurePendingReview();
        if (comment == null || comment.isBlank()) {
            throw new ScenarioTemplateDomainException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE);
        }
        reviewStatus = SkillReviewStatus.REJECTED;
        reviewComment = comment.trim();
        reviewedAt = Instant.now();
        enabled = false;
        publicationStatus = SkillPublicationStatus.OFFLINE;
    }

    /** 启用已审核模板。 */
    public void enable() {
        ensureApproved();
        enabled = true;
    }

    /** 发布已审核且已启用模板。 */
    public void publish() {
        ensureApproved();
        if (!enabled) {
            throw new ScenarioTemplateDomainException(ApiErrorCode.TEMPLATE_INVALID_STATE);
        }
        publicationStatus = SkillPublicationStatus.PUBLIC;
    }

    /** 下架模板。 */
    public void unpublish() {
        publicationStatus = SkillPublicationStatus.OFFLINE;
    }

    /** 停用模板并自动下架。 */
    public void disable() {
        enabled = false;
        publicationStatus = SkillPublicationStatus.OFFLINE;
    }

    /** 更新草稿并清除需要重新审核的生命周期状态。 */
    public void updateDraft(ScenarioTemplateDraft draft) {
        if (draft == null || draft.name() == null || draft.name().isBlank()
                || draft.promptId() == null || draft.promptVersionId() == null
                || draft.promptSnapshot() == null || draft.promptSnapshot().isBlank()) {
            throw new ScenarioTemplateDomainException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE);
        }
        name = draft.name().trim();
        normalizedName = name.toLowerCase(Locale.ROOT);
        icon = draft.icon() == null || draft.icon().isBlank() ? "🧩" : draft.icon().trim();
        description = draft.description() == null ? "" : draft.description().trim();
        promptId = draft.promptId();
        promptVersionId = draft.promptVersionId();
        promptSnapshot = draft.promptSnapshot();
        reviewStatus = SkillReviewStatus.PENDING;
        reviewComment = null;
        reviewedBy = null;
        reviewedAt = null;
        enabled = false;
        publicationStatus = SkillPublicationStatus.OFFLINE;
    }

    /** 逻辑删除已停用且已下架的模板，保留版本与项目快照引用。 */
    public void delete() {
        if (deleted || enabled || publicationStatus == SkillPublicationStatus.PUBLIC) {
            throw new ScenarioTemplateDomainException(ApiErrorCode.TEMPLATE_INVALID_STATE);
        }
        deleted = true;
    }

    /** 返回模板是否已公开发布。 */
    public boolean isPublic() {
        return publicationStatus == SkillPublicationStatus.PUBLIC;
    }

    private void ensurePendingReview() {
        if (reviewStatus != SkillReviewStatus.PENDING) {
            throw new ScenarioTemplateDomainException(ApiErrorCode.TEMPLATE_INVALID_STATE);
        }
    }

    private void ensureApproved() {
        if (reviewStatus != SkillReviewStatus.APPROVED) {
            throw new ScenarioTemplateDomainException(ApiErrorCode.TEMPLATE_REVIEW_REQUIRED);
        }
    }

    public String getName() { return name; }
    public String getNormalizedName() { return normalizedName; }
    public String getIcon() { return icon; }
    public String getDescription() { return description; }
    public UUID getPromptId() { return promptId; }
    public UUID getPromptVersionId() { return promptVersionId; }
    public String getPromptSnapshot() { return promptSnapshot; }
    public SkillReviewStatus getReviewStatus() { return reviewStatus; }
    public String getReviewComment() { return reviewComment; }
    public String getReviewedBy() { return reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }
    public boolean isEnabled() { return enabled; }
    public SkillPublicationStatus getPublicationStatus() { return publicationStatus; }
    public Long getLockVersion() { return lockVersion; }
    public boolean isDeleted() { return deleted; }
    /**
     * 记录当前发布版本号。
     *
     * @param version 当前发布版本号
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public void markPublishedVersion(int version) {
        if (version < MIN_PUBLISHED_VERSION) {
            throw new IllegalArgumentException("场景模板版本号无效");
        }
        publishedVersion = version;
    }

    /**
     * 返回当前发布版本号。
     *
     * @return 当前发布版本号
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public int getPublishedVersion() { return publishedVersion; }
}
