package com.nexumcraft.platform.session.service;

import com.nexumcraft.platform.project.domain.ProjectScenario;
import java.nio.file.Path;

/** 平台服务向 Nexum Runtime 请求创建或恢复会话的受控参数。 */
public record NexumSessionRequest(
        String platformId,
        Long projectId,
        Long workspaceId,
        ProjectScenario scenario,
        Long textModelId,
        Long multimodalModelId,
        Path workspaceDirectory) {
}
