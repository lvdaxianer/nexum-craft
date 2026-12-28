package com.nexumcraft.platform.workspace.repository;

import com.nexumcraft.platform.workspace.domain.WorkspaceTask;
import com.nexumcraft.platform.workspace.domain.WorkspaceTaskStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** 工作区任务持久化接口。 */
public interface WorkspaceTaskRepository extends JpaRepository<WorkspaceTask, UUID> {
    List<WorkspaceTask> findByPlatformIdAndWorkspaceId(String platformId, UUID workspaceId);

    /**
     * 批量统计指定工作区中的运行中任务，避免按工作区逐个查询。
     *
     * @param platformId 平台标识
     * @param workspaceIds 工作区标识集合
     * @param statuses 需要统计的任务状态
     * @return 按工作区聚合的任务数量
     * @author lvdaxianer@yeah.net
     * @date 2026-12-28
     */
    @Query("select task.workspaceId as workspaceId, count(task.id) as activeCount "
            + "from WorkspaceTask task where task.platformId = :platformId "
            + "and task.workspaceId in :workspaceIds and task.status in :statuses "
            + "group by task.workspaceId")
    List<ActiveTaskCount> findActiveTaskCountsByPlatformIdAndWorkspaceIdIn(
            @Param("platformId") String platformId,
            @Param("workspaceIds") List<UUID> workspaceIds,
            @Param("statuses") List<WorkspaceTaskStatus> statuses);

    /** 批量任务统计的 Repository 投影。 */
    interface ActiveTaskCount {
        /** @return 工作区标识 */
        UUID getWorkspaceId();

        /** @return 运行中任务数量 */
        long getActiveCount();
    }

    Optional<WorkspaceTask> findByPlatformIdAndWorkspaceIdAndId(
            String platformId, UUID workspaceId, UUID id);

    Optional<WorkspaceTask> findByPlatformIdAndWorkspaceIdAndTaskKey(
            String platformId, UUID workspaceId, String taskKey);
}
