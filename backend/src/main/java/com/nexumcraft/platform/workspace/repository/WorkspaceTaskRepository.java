package com.nexumcraft.platform.workspace.repository;

import com.nexumcraft.platform.workspace.domain.WorkspaceTask;
import java.util.Optional;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** 工作区任务持久化接口。 */
public interface WorkspaceTaskRepository extends JpaRepository<WorkspaceTask, Long> {
    List<WorkspaceTask> findByPlatformIdAndWorkspaceId(String platformId, Long workspaceId);

    Optional<WorkspaceTask> findByPlatformIdAndWorkspaceIdAndId(
            String platformId, Long workspaceId, Long id);

    Optional<WorkspaceTask> findByPlatformIdAndWorkspaceIdAndTaskKey(
            String platformId, Long workspaceId, String taskKey);
}
