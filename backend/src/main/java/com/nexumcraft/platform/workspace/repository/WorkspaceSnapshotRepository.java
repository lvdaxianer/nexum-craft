package com.nexumcraft.platform.workspace.repository;

import com.nexumcraft.platform.workspace.domain.WorkspaceSnapshot;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** 工作区快照持久化接口。 */
public interface WorkspaceSnapshotRepository extends JpaRepository<WorkspaceSnapshot, Long> {
    List<WorkspaceSnapshot> findByPlatformIdAndWorkspaceIdOrderByIdDesc(
            String platformId, Long workspaceId);

    Optional<WorkspaceSnapshot> findByPlatformIdAndWorkspaceIdAndId(
            String platformId, Long workspaceId, Long id);

    List<WorkspaceSnapshot> findByPlatformIdAndWorkspaceId(String platformId, Long workspaceId);
}
