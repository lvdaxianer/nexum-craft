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

/**
 * 场景模板版本中的不可变 Skill 快照。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
@Entity
@Table(name = "scenario_template_version_skills")
public class ScenarioTemplateVersionSkill {
    private static final long MIN_SKILL_VERSION = 1L;
    private static final int MIN_SORT_ORDER = 0;

    @Id
    private UUID id;

    @Column(name = "version_id", nullable = false)
    private UUID versionId;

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

    protected ScenarioTemplateVersionSkill() {
    }

    /**
     * 创建版本内的 Skill 快照。
     *
     * @param snapshot Skill 快照参数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public ScenarioTemplateVersionSkill(Snapshot snapshot) {
        if (snapshot == null || snapshot.versionId() == null || snapshot.skillId() == null
                || snapshot.skillVersion() < MIN_SKILL_VERSION
                || snapshot.skillName() == null || snapshot.skillName().isBlank()
                || snapshot.objectKey() == null || snapshot.objectKey().isBlank()
                || snapshot.sortOrder() < MIN_SORT_ORDER) {
            throw new IllegalArgumentException("场景模板版本 Skill 快照参数无效");
        }
        this.versionId = snapshot.versionId();
        this.skillId = snapshot.skillId();
        this.skillVersion = snapshot.skillVersion();
        this.skillName = snapshot.skillName().trim();
        this.objectKey = snapshot.objectKey();
        this.sortOrder = snapshot.sortOrder();
    }

    /**
     * Skill 版本快照的创建参数。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public record Snapshot(UUID versionId, UUID skillId, long skillVersion,
                           String skillName, String objectKey, int sortOrder) {
    }

    /**
     * 初始化 UUID 和审计时间。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    @PrePersist
    void initialize() {
        if (id == null) id = UuidV7Generator.nextUuid();
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    /**
     * 刷新更新时间。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    @PreUpdate
    void refresh() {
        updatedAt = Instant.now();
    }

    /**
     * 返回快照标识。
     *
     * @return 快照标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public UUID getId() { return id; }
    /**
     * 返回模板版本标识。
     *
     * @return 模板版本标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public UUID getVersionId() { return versionId; }
    /**
     * 返回 Skill 标识。
     *
     * @return Skill 标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public UUID getSkillId() { return skillId; }
    /**
     * 返回 Skill 版本。
     *
     * @return Skill 版本
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public long getSkillVersion() { return skillVersion; }
    /**
     * 返回 Skill 名称。
     *
     * @return Skill 名称
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public String getSkillName() { return skillName; }
    /**
     * 返回 Skill 包对象键。
     *
     * @return Skill 包对象键
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public String getObjectKey() { return objectKey; }
    /**
     * 返回排序号。
     *
     * @return 排序号
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public int getSortOrder() { return sortOrder; }
}
