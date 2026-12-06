package com.nexumcraft.platform.project.repository;

import java.util.UUID;

import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/**
 * 项目配置数据访问接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public interface ProjectRepository extends JpaRepository<ProjectConfiguration, UUID> {
    List<ProjectConfiguration> findByPlatformIdOrderByIdDesc(String platformId);

    Optional<ProjectConfiguration> findByPlatformIdAndId(String platformId, UUID id);

    List<ProjectConfiguration> findByPlatformIdAndIdIn(String platformId, List<UUID> ids);

    Optional<ProjectConfiguration> findByPlatformIdAndNameIgnoreCase(String platformId, String name);

    @Query("""
            select case when count(project) > 0 then true else false end
            from ProjectConfiguration project
            where project.platformId = :platformId
              and (project.textModelId = :modelId or project.multimodalModelId = :modelId)
            """)
    boolean existsByPlatformIdAndModelId(String platformId, UUID modelId);
}
