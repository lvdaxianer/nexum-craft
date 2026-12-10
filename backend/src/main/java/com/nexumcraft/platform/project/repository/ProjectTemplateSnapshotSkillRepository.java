package com.nexumcraft.platform.project.repository;

import com.nexumcraft.platform.project.domain.ProjectTemplateSnapshotSkill;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** 项目模板 Skill 快照持久化端口。 */
public interface ProjectTemplateSnapshotSkillRepository
        extends JpaRepository<ProjectTemplateSnapshotSkill, UUID> {
    /** 按快照读取 Skill。 */
    List<ProjectTemplateSnapshotSkill> findBySnapshotIdOrderBySortOrderAscIdAsc(UUID snapshotId);
}
