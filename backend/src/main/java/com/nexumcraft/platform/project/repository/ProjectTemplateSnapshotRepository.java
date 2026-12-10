package com.nexumcraft.platform.project.repository;

import com.nexumcraft.platform.project.domain.ProjectTemplateSnapshot;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** 项目模板快照持久化端口。 */
public interface ProjectTemplateSnapshotRepository extends JpaRepository<ProjectTemplateSnapshot, UUID> {
    /** 按项目查询快照。 */
    Optional<ProjectTemplateSnapshot> findByProjectId(UUID projectId);
}
