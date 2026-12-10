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
    @Id
    private UUID id;
    @Column(name = "project_id", nullable = false, unique = true)
    private UUID projectId;
    @Column(name = "source_template_id")
    private UUID sourceTemplateId;
    @Column(name = "template_name", nullable = false, length = 128)
    private String templateName;
    @Column(name = "prompt_id", nullable = false)
    private UUID promptId;
    @Column(name = "prompt_version_id", nullable = false)
    private UUID promptVersionId;
    @Column(name = "prompt_content", nullable = false, columnDefinition = "TEXT")
    private String promptContent;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ProjectTemplateSnapshot() {
    }

    public ProjectTemplateSnapshot(UUID projectId, UUID sourceTemplateId, String templateName,
                                   UUID promptId, UUID promptVersionId, String promptContent) {
        if (projectId == null || templateName == null || templateName.isBlank() || promptId == null
                || promptVersionId == null || promptContent == null || promptContent.isBlank()) {
            throw new IllegalArgumentException("项目模板快照参数无效");
        }
        this.projectId = projectId;
        this.sourceTemplateId = sourceTemplateId;
        this.templateName = templateName.trim();
        this.promptId = promptId;
        this.promptVersionId = promptVersionId;
        this.promptContent = promptContent;
    }

    @PrePersist
    void initialize() {
        if (id == null) id = UuidV7Generator.nextUuid();
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void refresh() {
        updatedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getProjectId() { return projectId; }
    public UUID getSourceTemplateId() { return sourceTemplateId; }
    public String getTemplateName() { return templateName; }
    public UUID getPromptId() { return promptId; }
    public UUID getPromptVersionId() { return promptVersionId; }
    public String getPromptContent() { return promptContent; }
}
