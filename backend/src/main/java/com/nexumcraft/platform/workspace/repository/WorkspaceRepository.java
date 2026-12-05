package com.nexumcraft.platform.workspace.repository;

import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** 工作区持久化接口。 */
public interface WorkspaceRepository extends JpaRepository<WorkspaceConfiguration, Long> {
    List<WorkspaceConfiguration> findByPlatformIdOrderByIdDesc(String platformId);

    List<WorkspaceConfiguration> findByPlatformIdAndProjectIdOrderByIdDesc(
            String platformId, Long projectId);

    Optional<WorkspaceConfiguration> findByPlatformIdAndId(String platformId, Long id);

    boolean existsByPlatformIdAndProjectIdAndNameIgnoreCase(String platformId, Long projectId, String name);
}
