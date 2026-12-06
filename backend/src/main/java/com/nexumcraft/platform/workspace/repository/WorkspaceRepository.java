package com.nexumcraft.platform.workspace.repository;

import java.util.UUID;

import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;

/** 工作区持久化接口。 */
public interface WorkspaceRepository extends JpaRepository<WorkspaceConfiguration, UUID> {
    List<WorkspaceConfiguration> findByPlatformIdOrderByIdDesc(String platformId);

    List<WorkspaceConfiguration> findByPlatformIdAndProjectIdOrderByIdDesc(
            String platformId, UUID projectId);

    List<WorkspaceConfiguration> findByPlatformIdAndProjectId(String platformId, UUID projectId);

    Optional<WorkspaceConfiguration> findByPlatformIdAndId(String platformId, UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from WorkspaceConfiguration w where w.platformId = :platformId and w.id = :id")
    Optional<WorkspaceConfiguration> findByPlatformIdAndIdForUpdate(String platformId, UUID id);

    boolean existsByPlatformIdAndProjectIdAndNameIgnoreCase(String platformId, UUID projectId, String name);
}
