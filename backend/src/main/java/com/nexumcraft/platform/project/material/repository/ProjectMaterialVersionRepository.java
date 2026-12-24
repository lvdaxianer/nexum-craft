package com.nexumcraft.platform.project.material.repository;

import com.nexumcraft.platform.project.material.domain.ProjectMaterialVersion;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** 项目资料版本持久化端口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-24
 */
public interface ProjectMaterialVersionRepository extends JpaRepository<ProjectMaterialVersion, UUID> {
    /** 按资料和版本号读取正文快照。 */
    Optional<ProjectMaterialVersion> findByMaterialIdAndVersion(UUID materialId, int version);
}
