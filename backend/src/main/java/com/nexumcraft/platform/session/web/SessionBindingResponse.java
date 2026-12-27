package com.nexumcraft.platform.session.web;

import java.util.UUID;
import java.util.List;

import com.nexumcraft.platform.project.web.ProjectRepositoryResponse;
import com.nexumcraft.platform.session.domain.SessionBinding;

/** 返回平台侧保存的 Nexum 会话恢复信息。 */
public record SessionBindingResponse(
        UUID projectId,
        UUID workspaceId,
        String scenario,
        String sessionId,
        UUID textModelId,
        UUID multimodalModelId,
        String modelSnapshot,
        Long lastEventSequence,
        Long personalSkillVersion,
        String status,
        String sessionRoute,
        List<ProjectRepositoryResponse> repositories) {
    public SessionBindingResponse(
            UUID projectId, UUID workspaceId, String scenario, String sessionId,
            UUID textModelId, UUID multimodalModelId, String modelSnapshot,
            Long lastEventSequence, String status, String sessionRoute) {
        this(projectId, workspaceId, scenario, sessionId, textModelId, multimodalModelId,
                modelSnapshot, lastEventSequence, null, status, sessionRoute, List.of());
    }

    public static SessionBindingResponse from(SessionBinding binding) {
        return from(binding, List.of());
    }

    public static SessionBindingResponse from(
            SessionBinding binding, List<ProjectRepositoryResponse> repositories) {
        return new SessionBindingResponse(
                binding.getProjectId(), binding.getWorkspaceId(), binding.getScenario().value(),
                binding.getSessionId(), binding.getTextModelId(), binding.getMultimodalModelId(),
                binding.getModelSnapshot(), binding.getLastEventSequence(), binding.getPersonalSkillVersion(), binding.getStatus().name(),
                "/projects/" + binding.getProjectId() + "/workspaces/"
                        + binding.getWorkspaceId() + "/session", repositories);
    }
}
