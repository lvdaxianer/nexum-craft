package com.nexumcraft.platform.project.domain;

import java.time.Instant;
import java.util.UUID;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * 平台范围内的项目配置及其双模型绑定。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
@Entity
@Table(name = "projects")
public class ProjectConfiguration extends BasePlatformEntity {
    @Column(name = "owner_id")
    private UUID ownerId;

    @Column(nullable = false, length = 128)
    private String name;

    @Column(nullable = false, length = 500)
    private String description;

    @Column(name = "project_context", nullable = false, columnDefinition = "TEXT")
    private String context = "";

    @Enumerated(EnumType.STRING)
    @Column(name = "scenario_key", nullable = false, length = 32)
    private ProjectScenario scenario;

    @Enumerated(EnumType.STRING)
    @Column(name = "project_type", nullable = false, length = 32)
    private ProjectType type;

    @Column(nullable = false, length = 512)
    private String source;

    @Column(name = "text_model_id", nullable = false)
    private UUID textModelId;

    @Column(name = "multimodal_model_id", nullable = false)
    private UUID multimodalModelId;

    @Column(name = "template_id")
    private UUID templateId;

    @Column(name = "prompt_snapshot", columnDefinition = "TEXT")
    private String promptSnapshot;

    @Version
    @Column(nullable = false)
    private Long version;

    @Column(nullable = false)
    private boolean archived;

    @Column(nullable = false)
    private boolean deleted;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Column(name = "deleted_by", length = 128)
    private String deletedBy;

    protected ProjectConfiguration() {
    }

    public ProjectConfiguration(
            String platformId, String name, String description, ProjectType type, String source,
            UUID textModelId, UUID multimodalModelId) {
        this(platformId, null, name, description, ProjectScenario.DELIVERY, type, source,
                textModelId, multimodalModelId);
    }

    /**
     * 创建绑定用户所有者的项目配置。
     *
     * @param platformId 平台标识
     * @param ownerId 项目所有者
     * @param name 项目名称
     * @param description 项目描述
     * @param type 项目类型
     * @param source 项目来源
     * @param textModelId 文本模型标识
     * @param multimodalModelId 多模态模型标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    public ProjectConfiguration(
            String platformId, UUID ownerId, String name, String description,
            ProjectType type, String source, UUID textModelId, UUID multimodalModelId) {
        this(platformId, ownerId, name, description, ProjectScenario.DELIVERY, type, source,
                textModelId, multimodalModelId);
    }

    public ProjectConfiguration(
            String platformId, String name, String description, ProjectScenario scenario,
            ProjectType type, String source, UUID textModelId, UUID multimodalModelId) {
        this(platformId, null, name, description, scenario, type, source,
                textModelId, multimodalModelId);
    }

    /**
     * 创建带场景和用户所有者的项目配置。
     *
     * @param platformId 平台标识
     * @param ownerId 项目所有者
     * @param name 项目名称
     * @param description 项目描述
     * @param scenario 项目场景
     * @param type 项目类型
     * @param source 项目来源
     * @param textModelId 文本模型标识
     * @param multimodalModelId 多模态模型标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    public ProjectConfiguration(
            String platformId, UUID ownerId, String name, String description,
            ProjectScenario scenario, ProjectType type, String source,
            UUID textModelId, UUID multimodalModelId) {
        super(platformId);
        this.ownerId = ownerId;
        updateFields(name, description, scenario, type, source, textModelId, multimodalModelId);
        version = 0L;
        archived = false;
        deleted = false;
    }

    public void updateFields(
            String name, String description, ProjectType type, String source,
            UUID textModelId, UUID multimodalModelId) {
        updateFields(name, description, ProjectScenario.DELIVERY, type, source,
                textModelId, multimodalModelId);
    }

    public void updateFields(
            String name, String description, ProjectScenario scenario, ProjectType type, String source,
            UUID textModelId, UUID multimodalModelId) {
        this.name = name;
        this.description = description;
        this.scenario = scenario;
        this.type = type;
        this.source = source;
        this.textModelId = textModelId;
        this.multimodalModelId = multimodalModelId;
    }

    /**
     * 只更新项目名称和描述，保留项目配置及模型绑定。
     *
     * @param name 项目名称
     * @param description 项目描述
     * @author lvdaxianer@yeah.net
     * @date 2026-12-13
     */
    public void updateMetadata(String name, String description) {
        this.name = name;
        this.description = description;
    }

    /**
     * 更新项目上下文并将空白内容规范化为空字符串。
     *
     * @param context 项目长期上下文
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public void updateContext(String context) {
        this.context = normalizeContext(context);
    }

    /**
     * 更新项目名称、描述和上下文。
     *
     * @param name 项目名称
     * @param description 项目描述
     * @param context 项目长期上下文
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public void updateMetadata(String name, String description, String context) {
        updateMetadata(name, description);
        updateContext(context);
    }

    public String getName() { return name; }
    public UUID getOwnerId() { return ownerId; }
    public String getDescription() { return description; }
    public String getContext() { return context; }
    public ProjectScenario getScenario() { return scenario; }
    public ProjectType getType() { return type; }
    public String getSource() { return source; }
    public UUID getTextModelId() { return textModelId; }
    public UUID getMultimodalModelId() { return multimodalModelId; }
    public boolean isArchived() { return archived; }

    /**
     * 判断项目是否已逻辑删除。
     *
     * @return 已逻辑删除返回 true，否则返回 false
     * @author lvdaxianer@yeah.net
     * @date 2026-12-10
     */
    public boolean isDeleted() { return deleted; }

    /** 固化项目创建时的模板来源和 Prompt 正文快照。 */
    public void bindTemplateSnapshot(UUID templateId, String promptSnapshot) {
        this.templateId = templateId;
        this.promptSnapshot = promptSnapshot;
    }

    public UUID getTemplateId() { return templateId; }
    public String getPromptSnapshot() { return promptSnapshot; }
    public void archive() { archived = true; }
    public void restore() { archived = false; }

    /**
     * 标记项目已逻辑删除并记录操作者。
     *
     * @param actorId 删除操作者
     * @author lvdaxianer@yeah.net
     * @date 2026-12-10
     */
    public void markDeleted(UUID actorId) {
        deleted = true;
        deletedAt = Instant.now();
        deletedBy = actorId.toString();
    }

    private String normalizeContext(String value) {
        return value == null ? "" : value.trim();
    }
}
