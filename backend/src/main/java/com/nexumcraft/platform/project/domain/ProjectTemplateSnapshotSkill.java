package com.nexumcraft.platform.project.domain;

import com.nexumcraft.platform.common.persistence.UuidV7Generator;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** 项目模板快照中的不可变 Skill 引用。 */
@Entity
@Table(name = "project_template_snapshot_skills")
public class ProjectTemplateSnapshotSkill {
    @Id
    private UUID id;
    @Column(name = "snapshot_id", nullable = false)
    private UUID snapshotId;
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

    protected ProjectTemplateSnapshotSkill() {
    }

    public ProjectTemplateSnapshotSkill(UUID snapshotId, UUID skillId, long skillVersion,
                                        String skillName, String objectKey, int sortOrder) {
        if (snapshotId == null || skillId == null || skillVersion < 1
                || skillName == null || skillName.isBlank()
                || objectKey == null || objectKey.isBlank()) {
            throw new IllegalArgumentException("项目 Skill 快照参数无效");
        }
        this.snapshotId = snapshotId;
        this.skillId = skillId;
        this.skillVersion = skillVersion;
        this.skillName = skillName.trim();
        this.objectKey = objectKey;
        this.sortOrder = sortOrder;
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
    public UUID getSnapshotId() { return snapshotId; }
    public UUID getSkillId() { return skillId; }
    public long getSkillVersion() { return skillVersion; }
    public String getSkillName() { return skillName; }
    public String getObjectKey() { return objectKey; }
    public int getSortOrder() { return sortOrder; }
}
