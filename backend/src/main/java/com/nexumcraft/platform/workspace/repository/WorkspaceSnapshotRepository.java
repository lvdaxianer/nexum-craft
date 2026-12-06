package com.nexumcraft.platform.workspace.repository;

import java.util.UUID;

import com.nexumcraft.platform.workspace.domain.WorkspaceSnapshot;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** 工作区快照持久化接口。 */
public interface WorkspaceSnapshotRepository extends JpaRepository<WorkspaceSnapshot, UUID> {
    List<WorkspaceSnapshot> findByPlatformIdAndWorkspaceIdOrderByIdDesc(
            String platformId, UUID workspaceId);

    Optional<WorkspaceSnapshot> findByPlatformIdAndWorkspaceIdAndId(
            String platformId, UUID workspaceId, UUID id);

    List<WorkspaceSnapshot> findByPlatformIdAndWorkspaceId(String platformId, UUID workspaceId);
}
