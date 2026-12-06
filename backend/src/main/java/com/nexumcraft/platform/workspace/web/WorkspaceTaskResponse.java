package com.nexumcraft.platform.workspace.web;

import java.util.UUID;

import com.nexumcraft.platform.workspace.domain.WorkspaceTask;
import com.nexumcraft.platform.workspace.domain.WorkspaceTaskStatus;

/** 工作区任务响应。 */
public record WorkspaceTaskResponse(
        UUID id, String title, WorkspaceTaskStatus status, int progress, String message, boolean canCancel) {
    public static WorkspaceTaskResponse from(WorkspaceTask task) {
        return new WorkspaceTaskResponse(
                task.getId(), task.getTitle(), task.getStatus(), task.getProgress(),
                task.getMessage(), task.getStatus() == WorkspaceTaskStatus.QUEUED
                        || task.getStatus() == WorkspaceTaskStatus.PROCESSING);
    }
}
