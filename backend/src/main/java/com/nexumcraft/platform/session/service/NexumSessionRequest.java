package com.nexumcraft.platform.session.service;

import java.util.UUID;

import com.nexumcraft.platform.project.domain.ProjectScenario;
import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.workspace.service.WorkspaceSessionPromptRenderer.RepositoryContext;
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
        List<NexumSkillGateway.SessionSkillSource> sessionSkills,
        List<RepositoryContext> repositories,
        String projectContext) {

    public NexumSessionRequest {
        sessionSkills = sessionSkills == null ? List.of() : List.copyOf(sessionSkills);
        repositories = repositories == null ? List.of() : List.copyOf(repositories);
        projectContext = projectContext == null ? "" : projectContext.trim();
    }

    /** 保留既有完整构造方式，项目上下文默认为空。 */
    public NexumSessionRequest(
            String platformId, UUID userId, UUID projectId, UUID workspaceId,
            ProjectScenario scenario, UUID textModelId, UUID multimodalModelId,
            Path workspaceDirectory, String workspaceName, ProjectType projectType,
            String projectPrompt, String userPrompt,
            List<NexumSkillGateway.SessionSkillSource> sessionSkills,
            List<RepositoryContext> repositories) {
        this(platformId, userId, projectId, workspaceId, scenario, textModelId, multimodalModelId,
                workspaceDirectory, workspaceName, projectType, projectPrompt, userPrompt,
                sessionSkills, repositories, "");
    }

    /** 保留既有调用方的构造方式，动态上下文由服务端使用安全默认值补齐。 */
    public NexumSessionRequest(
            String platformId, UUID userId, UUID projectId, UUID workspaceId,
            ProjectScenario scenario, UUID textModelId, UUID multimodalModelId,
            Path workspaceDirectory) {
        this(platformId, userId, projectId, workspaceId, scenario, textModelId, multimodalModelId,
                workspaceDirectory, workspaceId == null ? "" : workspaceId.toString(), null, null, null,
                List.of(), List.of(), "");
    }

    /** 保留旧调用方的完整构造方式，项目 Prompt 快照默认为空。 */
    public NexumSessionRequest(
            String platformId, UUID userId, UUID projectId, UUID workspaceId,
            ProjectScenario scenario, UUID textModelId, UUID multimodalModelId,
            Path workspaceDirectory, String workspaceName, ProjectType projectType,
            String userPrompt) {
        this(platformId, userId, projectId, workspaceId, scenario, textModelId, multimodalModelId,
                workspaceDirectory, workspaceName, projectType, null, userPrompt, List.of(), List.of(), "");
    }

    /** 保留完整 Prompt 构造方式，默认不绑定 Session Skill。 */
    public NexumSessionRequest(
            String platformId, UUID userId, UUID projectId, UUID workspaceId,
            ProjectScenario scenario, UUID textModelId, UUID multimodalModelId,
            Path workspaceDirectory, String workspaceName, ProjectType projectType,
            String projectPrompt, String userPrompt) {
        this(platformId, userId, projectId, workspaceId, scenario, textModelId, multimodalModelId,
                workspaceDirectory, workspaceName, projectType, projectPrompt, userPrompt, List.of(), List.of(), "");
    }

    /** 保留完整 Prompt 构造方式，并附带私有 Session Skill。 */
    public NexumSessionRequest(
            String platformId, UUID userId, UUID projectId, UUID workspaceId,
            ProjectScenario scenario, UUID textModelId, UUID multimodalModelId,
            Path workspaceDirectory, String workspaceName, ProjectType projectType,
            String projectPrompt, String userPrompt,
            List<NexumSkillGateway.SessionSkillSource> sessionSkills) {
        this(platformId, userId, projectId, workspaceId, scenario, textModelId, multimodalModelId,
                workspaceDirectory, workspaceName, projectType, projectPrompt, userPrompt,
                sessionSkills, List.of(), "");
    }

    /**
     * 返回带有模板私有 Skill 来源的会话请求。
     */
    public NexumSessionRequest withSessionSkills(List<NexumSkillGateway.SessionSkillSource> skills) {
        return new NexumSessionRequest(platformId, userId, projectId, workspaceId, scenario,
                textModelId, multimodalModelId, workspaceDirectory, workspaceName, projectType,
                projectPrompt, userPrompt, skills, repositories, projectContext);
    }

    /** 返回携带当前项目上下文的受控会话请求。 */
    public NexumSessionRequest withProjectContext(String context) {
        return new NexumSessionRequest(platformId, userId, projectId, workspaceId, scenario,
                textModelId, multimodalModelId, workspaceDirectory, workspaceName, projectType,
                projectPrompt, userPrompt, sessionSkills, repositories, context);
    }
}
