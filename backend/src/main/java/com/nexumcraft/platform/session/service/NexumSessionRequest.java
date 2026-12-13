package com.nexumcraft.platform.session.service;

import java.util.UUID;

import com.nexumcraft.platform.project.domain.ProjectScenario;
import com.nexumcraft.platform.project.domain.ProjectType;
import java.nio.file.Path;
import java.util.List;

/** 平台服务向 Nexum Runtime 请求创建或恢复会话的受控参数。 */
public record NexumSessionRequest(
        String platformId,
        UUID userId,
        UUID projectId,
        UUID workspaceId,
        ProjectScenario scenario,
        UUID textModelId,
        UUID multimodalModelId,
        Path workspaceDirectory,
        String workspaceName,
        ProjectType projectType,
        String projectPrompt,
        String userPrompt,
        List<NexumSkillGateway.SessionSkillSource> sessionSkills) {

    public NexumSessionRequest {
        sessionSkills = sessionSkills == null ? List.of() : List.copyOf(sessionSkills);
    }

    /** 保留既有调用方的构造方式，动态上下文由服务端使用安全默认值补齐。 */
    public NexumSessionRequest(
            String platformId, UUID userId, UUID projectId, UUID workspaceId,
            ProjectScenario scenario, UUID textModelId, UUID multimodalModelId,
            Path workspaceDirectory) {
        this(platformId, userId, projectId, workspaceId, scenario, textModelId, multimodalModelId,
                workspaceDirectory, workspaceId == null ? "" : workspaceId.toString(), null, null, null,
                List.of());
    }

    /** 保留旧调用方的完整构造方式，项目 Prompt 快照默认为空。 */
    public NexumSessionRequest(
            String platformId, UUID userId, UUID projectId, UUID workspaceId,
            ProjectScenario scenario, UUID textModelId, UUID multimodalModelId,
            Path workspaceDirectory, String workspaceName, ProjectType projectType,
            String userPrompt) {
        this(platformId, userId, projectId, workspaceId, scenario, textModelId, multimodalModelId,
                workspaceDirectory, workspaceName, projectType, null, userPrompt, List.of());
    }

    /** 保留完整 Prompt 构造方式，默认不绑定 Session Skill。 */
    public NexumSessionRequest(
            String platformId, UUID userId, UUID projectId, UUID workspaceId,
            ProjectScenario scenario, UUID textModelId, UUID multimodalModelId,
            Path workspaceDirectory, String workspaceName, ProjectType projectType,
            String projectPrompt, String userPrompt) {
        this(platformId, userId, projectId, workspaceId, scenario, textModelId, multimodalModelId,
                workspaceDirectory, workspaceName, projectType, projectPrompt, userPrompt, List.of());
    }

    /**
     * 返回带有模板私有 Skill 来源的会话请求。
     */
    public NexumSessionRequest withSessionSkills(List<NexumSkillGateway.SessionSkillSource> skills) {
        return new NexumSessionRequest(platformId, userId, projectId, workspaceId, scenario,
                textModelId, multimodalModelId, workspaceDirectory, workspaceName, projectType,
                projectPrompt, userPrompt, skills);
    }
}
