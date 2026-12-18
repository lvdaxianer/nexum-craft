package com.nexumcraft.platform.project.web;

import java.util.UUID;
import java.util.List;

import com.nexumcraft.platform.project.domain.ProjectProvisioning;

/** 项目初始化与会话入口响应。 */
public record ProjectProvisionResponse(
        UUID provisioningId,
        UUID projectId,
        UUID workspaceId,
        String sessionId,
        String status,
        String checkpoint,
        String sessionRoute,
        String workspacePath,
        String errorCode,
        String errorMessage,
        boolean retryable,
        List<ProjectRepositoryResponse> repositories) {
    public ProjectProvisionResponse(
            UUID provisioningId, UUID projectId, UUID workspaceId, String sessionId, String status,
            String checkpoint, String sessionRoute, String workspacePath, String errorCode,
            String errorMessage, boolean retryable) {
        this(provisioningId, projectId, workspaceId, sessionId, status, checkpoint, sessionRoute,
                workspacePath, errorCode, errorMessage, retryable, List.of());
    }

    public static ProjectProvisionResponse from(ProjectProvisioning provisioning, String workspacePath) {
        return from(provisioning, workspacePath, List.of());
    }

    public static ProjectProvisionResponse from(
            ProjectProvisioning provisioning, String workspacePath,
            List<ProjectRepositoryResponse> repositories) {
        String route = provisioning.getProjectId() == null || provisioning.getWorkspaceId() == null
                ? null
                : "/projects/" + provisioning.getProjectId()
                        + "/workspaces/" + provisioning.getWorkspaceId() + "/session";
        return new ProjectProvisionResponse(
                provisioning.getId(), provisioning.getProjectId(), provisioning.getWorkspaceId(),
                provisioning.getSessionId(), provisioning.getStatus().name(),
                provisioning.getCheckpoint(), route, workspacePath, provisioning.getErrorCode(),
                provisioning.getErrorMessage(), provisioning.isRetryable(), repositories);
    }
}
