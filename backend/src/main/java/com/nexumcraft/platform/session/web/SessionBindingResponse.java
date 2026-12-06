package com.nexumcraft.platform.session.web;

import java.util.UUID;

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
        String status,
        String sessionRoute) {
    public static SessionBindingResponse from(SessionBinding binding) {
        return new SessionBindingResponse(
                binding.getProjectId(), binding.getWorkspaceId(), binding.getScenario().value(),
                binding.getSessionId(), binding.getTextModelId(), binding.getMultimodalModelId(),
                binding.getModelSnapshot(), binding.getLastEventSequence(), binding.getStatus().name(),
                "/projects/" + binding.getProjectId() + "/workspaces/"
                        + binding.getWorkspaceId() + "/session");
    }
}
