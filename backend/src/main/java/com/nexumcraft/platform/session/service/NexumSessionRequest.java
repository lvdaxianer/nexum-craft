package com.nexumcraft.platform.session.service;

import java.util.UUID;

import com.nexumcraft.platform.project.domain.ProjectScenario;
import java.nio.file.Path;

/** 平台服务向 Nexum Runtime 请求创建或恢复会话的受控参数。 */
public record NexumSessionRequest(
        String platformId,
        UUID userId,
        UUID projectId,
        UUID workspaceId,
        ProjectScenario scenario,
        UUID textModelId,
        UUID multimodalModelId,
        Path workspaceDirectory) {
}
