package com.nexumcraft.platform.project.domain;

import com.nexumcraft.platform.common.persistence.UuidV7Generator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;

/** 项目创建时克隆的模板与 Prompt 不可变快照。 */
@Entity
@Table(name = "project_template_snapshots", uniqueConstraints = {
        @UniqueConstraint(name = "uk_project_template_snapshots_project", columnNames = "project_id")
})
public class ProjectTemplateSnapshot {
    private static final int LEGACY_TEMPLATE_VERSION = 1;

    @Id
    private UUID id;
    @Column(name = "project_id", nullable = false, unique = true)
    private UUID projectId;
    @Column(name = "source_template_id")
    private UUID sourceTemplateId;
    @Column(name = "source_template_version")
    private Integer sourceTemplateVersion;
    @Column(name = "template_name", nullable = false, length = 128)
    private String templateName;
    @Column(name = "prompt_id")
    private UUID promptId;
    @Column(name = "prompt_version_id")
    private UUID promptVersionId;
    @Column(name = "prompt_content", columnDefinition = "TEXT")
    private String promptContent;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ProjectTemplateSnapshot() {
    }

    /**
     * 创建兼容旧调用的项目模板快照。
     *
     * @param projectId 项目标识
     * @param sourceTemplateId 源模板标识
     * @param templateName 模板名称
     * @param promptId Prompt 标识
     * @param promptVersionId Prompt 版本标识
     * @param promptContent Prompt 正文
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public ProjectTemplateSnapshot(UUID projectId, UUID sourceTemplateId, String templateName,
                                   UUID promptId, UUID promptVersionId, String promptContent) {
        this(new Binding(projectId, sourceTemplateId,
                sourceTemplateId == null ? null : LEGACY_TEMPLATE_VERSION,
                templateName, promptId, promptVersionId, promptContent));
    }

    /**
     * 创建带场景模板版本号的项目快照。
     *
     * @param binding 项目模板快照参数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public ProjectTemplateSnapshot(Binding binding) {
        if (binding == null || binding.projectId() == null || binding.templateName() == null
                || binding.templateName().isBlank()) {
            throw new IllegalArgumentException("项目模板快照参数无效");
        }
        boolean hasPrompt = binding.promptId() != null || binding.promptVersionId() != null
                || binding.promptContent() != null;
        if (hasPrompt && (binding.promptId() == null || binding.promptVersionId() == null
                || binding.promptContent() == null || binding.promptContent().isBlank())) {
            throw new IllegalArgumentException("项目模板快照 Prompt 参数无效");
        }
        this.projectId = binding.projectId();
        this.sourceTemplateId = binding.sourceTemplateId();
        if (binding.sourceTemplateId() != null
                && (binding.sourceTemplateVersion() == null || binding.sourceTemplateVersion() < 1)) {
            throw new IllegalArgumentException("项目模板版本快照参数无效");
        }
        this.sourceTemplateVersion = binding.sourceTemplateVersion();
        this.templateName = binding.templateName().trim();
        this.promptId = binding.promptId();
        this.promptVersionId = binding.promptVersionId();
        this.promptContent = binding.promptContent();
    }

    /**
     * 项目模板快照的创建参数。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public record Binding(UUID projectId, UUID sourceTemplateId, Integer sourceTemplateVersion,
                          String templateName, UUID promptId, UUID promptVersionId,
                          String promptContent) {
    }

    /** 初始化 UUID 和审计时间。 */
    @PrePersist
    void initialize() {
        if (id == null) id = UuidV7Generator.nextUuid();
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    /** 刷新更新时间。 */
    @PreUpdate
    void refresh() {
        updatedAt = Instant.now();
    }

    /** 返回快照标识。 */
    public UUID getId() { return id; }
    /** 返回项目标识。 */
    public UUID getProjectId() { return projectId; }
    /** 返回源模板标识。 */
    public UUID getSourceTemplateId() { return sourceTemplateId; }
    /**
     * 返回源模板版本。
     *
     * @return 源模板版本
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public Integer getSourceTemplateVersion() { return sourceTemplateVersion; }
    /** 返回模板名称。 */
    public String getTemplateName() { return templateName; }
    /** 返回 Prompt 标识。 */
    public UUID getPromptId() { return promptId; }
    /** 返回 Prompt 版本标识。 */
    public UUID getPromptVersionId() { return promptVersionId; }
    /** 返回 Prompt 正文快照。 */
    public String getPromptContent() { return promptContent; }
}
