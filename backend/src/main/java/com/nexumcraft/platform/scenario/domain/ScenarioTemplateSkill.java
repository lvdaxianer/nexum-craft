package com.nexumcraft.platform.scenario.domain;

import com.nexumcraft.platform.common.persistence.UuidV7Generator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** 场景模板中的不可变 Skill 引用快照。 */
@Entity
@Table(name = "scenario_template_skills")
public class ScenarioTemplateSkill {
    @Id
    private UUID id;
    @Column(name = "template_id", nullable = false)
    private UUID templateId;
    @Column(name = "skill_id", nullable = false)
    private UUID skillId;
    @Column(name = "skill_version", nullable = false)
    private long skillVersion;
    @Column(name = "skill_name", nullable = false, length = 128)
    private String skillName;
    @Column(name = "object_key", nullable = false, length = 512)
    private String objectKey;
    @Column(name = "sort_order", nullable = false)
    private int sortOrder;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ScenarioTemplateSkill() {
    }

    private ScenarioTemplateSkill(UUID templateId, UUID skillId, long skillVersion,
                                  String skillName, String objectKey, int sortOrder) {
        if (templateId == null || skillId == null || skillVersion < 1
                || skillName == null || skillName.isBlank()
                || objectKey == null || objectKey.isBlank()) {
            throw new IllegalArgumentException("场景模板 Skill 快照参数无效");
        }
        this.templateId = templateId;
        this.skillId = skillId;
        this.skillVersion = skillVersion;
        this.skillName = skillName.trim();
        this.objectKey = objectKey;
        this.sortOrder = sortOrder;
    }

    /** 创建不可变 Skill 引用快照。 */
    public static ScenarioTemplateSkill create(UUID templateId, UUID skillId, long skillVersion,
                                               String skillName, String objectKey, int sortOrder) {
        return new ScenarioTemplateSkill(templateId, skillId, skillVersion, skillName,
                objectKey, sortOrder);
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
    public UUID getTemplateId() { return templateId; }
    public UUID getSkillId() { return skillId; }
    public long getSkillVersion() { return skillVersion; }
    public String getSkillName() { return skillName; }
    public String getObjectKey() { return objectKey; }
    public int getSortOrder() { return sortOrder; }
}
