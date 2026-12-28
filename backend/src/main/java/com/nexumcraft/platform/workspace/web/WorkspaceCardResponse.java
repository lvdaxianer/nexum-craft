package com.nexumcraft.platform.workspace.web;

import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * 工作区列表卡片响应，仅包含列表展示所需字段。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
public record WorkspaceCardResponse(
        UUID id,
        String name,
        UUID projectId,
        String projectName,
        ProjectType type,
        String branch,
        WorkspaceStatus status,
        List<String> tags,
        Instant updatedAt,
        boolean archived) {
    /**
     * 从工作区配置和已批量读取的项目名称组装卡片。
     *
     * @param workspace 工作区配置
     * @param projectName 项目名称
     * @return 工作区卡片响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-28
     */
    public static WorkspaceCardResponse from(
            WorkspaceConfiguration workspace, String projectName) {
        return new WorkspaceCardResponse(
                workspace.getId(), workspace.getName(), workspace.getProjectId(), projectName,
                workspace.getType(), workspace.getBranch(), workspace.getStatus(),
                workspace.getTags(), workspace.getUpdatedAt(), workspace.isArchived());
    }
}
