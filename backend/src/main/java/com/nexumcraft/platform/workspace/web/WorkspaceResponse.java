package com.nexumcraft.platform.workspace.web;

import java.util.UUID;

import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceStatus;
import com.nexumcraft.platform.workspace.domain.WorkspaceTask;
import java.time.Instant;
import java.util.List;

/** 工作区公共响应。 */
public record WorkspaceResponse(
        UUID id,
        String name,
        UUID projectId,
        String projectName,
        ProjectType type,
        String branch,
        String path,
        WorkspaceStatus status,
        List<String> tags,
        Instant updatedAt,
        WorkspaceTaskResponse agentTask,
        boolean archived) {
    public static WorkspaceResponse from(
            WorkspaceConfiguration workspace, String projectName, WorkspaceTask task) {
        return new WorkspaceResponse(
                workspace.getId(), workspace.getName(), workspace.getProjectId(), projectName,
                workspace.getType(), workspace.getBranch(), workspace.getPath(), workspace.getStatus(),
                workspace.getTags(), workspace.getUpdatedAt(),
                task == null ? null : WorkspaceTaskResponse.from(task), workspace.isArchived());
    }
}
