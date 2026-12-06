package com.nexumcraft.platform.workspace.repository;

import java.util.UUID;

import com.nexumcraft.platform.workspace.domain.WorkspaceTask;
import java.util.Optional;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** 工作区任务持久化接口。 */
public interface WorkspaceTaskRepository extends JpaRepository<WorkspaceTask, UUID> {
    List<WorkspaceTask> findByPlatformIdAndWorkspaceId(String platformId, UUID workspaceId);

    Optional<WorkspaceTask> findByPlatformIdAndWorkspaceIdAndId(
            String platformId, UUID workspaceId, UUID id);

    Optional<WorkspaceTask> findByPlatformIdAndWorkspaceIdAndTaskKey(
            String platformId, UUID workspaceId, String taskKey);
}
