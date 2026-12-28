package com.nexumcraft.platform.workspace.repository;

import java.util.UUID;

import com.nexumcraft.platform.workspace.domain.WorkspaceSnapshot;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** 工作区快照持久化接口。 */
public interface WorkspaceSnapshotRepository extends JpaRepository<WorkspaceSnapshot, UUID> {
    /** 读取快照面板的最近记录，避免历史快照无限增长导致全量加载。 */
    List<WorkspaceSnapshot> findTop100ByPlatformIdAndWorkspaceIdOrderByIdDesc(
            String platformId, UUID workspaceId);

    Optional<WorkspaceSnapshot> findByPlatformIdAndWorkspaceIdAndId(
            String platformId, UUID workspaceId, UUID id);

    List<WorkspaceSnapshot> findByPlatformIdAndWorkspaceId(String platformId, UUID workspaceId);
}
