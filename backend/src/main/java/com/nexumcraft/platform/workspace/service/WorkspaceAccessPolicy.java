package com.nexumcraft.platform.workspace.service;

import java.util.UUID;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import org.springframework.stereotype.Service;

/**
 * 统一校验项目与工作区的归档访问边界。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
@Service
public class WorkspaceAccessPolicy {
    private final PlatformProperties platformProperties;
    private final ProjectRepository projectRepository;
    private final WorkspaceRepository workspaceRepository;

    /**
     * 创建归档访问策略。
     *
     * @param platformProperties 平台配置
     * @param projectRepository 项目仓储
     * @param workspaceRepository 工作区仓储
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     */
    public WorkspaceAccessPolicy(
            PlatformProperties platformProperties,
            ProjectRepository projectRepository,
            WorkspaceRepository workspaceRepository) {
        this.platformProperties = platformProperties;
        this.projectRepository = projectRepository;
        this.workspaceRepository = workspaceRepository;
    }

    /**
     * 要求项目处于进行中状态。
     *
     * @param projectId 项目标识
     * @return 项目实体
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     */
    public ProjectConfiguration requireActiveProject(UUID projectId) {
        ProjectConfiguration project = projectRepository
                .findByPlatformIdAndIdAndDeletedFalse(platformId(), projectId)
                .orElseThrow(() -> new WorkspaceException(ApiErrorCode.NOT_FOUND));
        if (project.isArchived()) {
            throw new WorkspaceException(ApiErrorCode.PROJECT_ARCHIVED);
        }
        return project;
    }

    /**
     * 按当前主体要求项目处于进行中状态，普通用户只能访问自己的项目。
     *
     * @param actor 当前主体
     * @param projectId 项目标识
     * @return 项目实体
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    public ProjectConfiguration requireActiveProject(AuthenticatedUser actor, UUID projectId) {
        var project = actor.isPlatformAdmin()
                ? projectRepository.findByPlatformIdAndIdAndDeletedFalse(platformId(), projectId)
                : projectRepository.findByPlatformIdAndOwnerIdAndIdAndDeletedFalse(
                        platformId(), actor.id(), projectId);
        ProjectConfiguration result = project
                .orElseThrow(() -> new WorkspaceException(ApiErrorCode.NOT_FOUND));
        if (result.isArchived()) {
            throw new WorkspaceException(ApiErrorCode.PROJECT_ARCHIVED);
        }
        return result;
    }

    /**
     * 要求工作区及其项目均处于进行中状态。
     *
     * @param workspaceId 工作区标识
     * @return 工作区实体
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     */
    public WorkspaceConfiguration requireActiveWorkspace(UUID workspaceId) {
        WorkspaceConfiguration workspace = workspaceRepository
                .findByPlatformIdAndId(platformId(), workspaceId)
                .orElseThrow(() -> new WorkspaceException(ApiErrorCode.NOT_FOUND));
        requireActiveProject(workspace.getProjectId());
        if (workspace.isDeleting()) {
            throw new WorkspaceException(ApiErrorCode.WORKSPACE_DELETING);
        }
        if (workspace.isArchived()) {
            throw new WorkspaceException(ApiErrorCode.WORKSPACE_ARCHIVED);
        }
        return workspace;
    }

    /**
     * 按当前主体要求工作区及其项目处于进行中状态。
     *
     * @param actor 当前主体
     * @param workspaceId 工作区标识
     * @return 工作区实体
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    public WorkspaceConfiguration requireActiveWorkspace(
            AuthenticatedUser actor, UUID workspaceId) {
        WorkspaceConfiguration workspace = requireWorkspace(actor, workspaceId);
        requireActiveProject(actor, workspace.getProjectId());
        if (workspace.isDeleting()) {
            throw new WorkspaceException(ApiErrorCode.WORKSPACE_DELETING);
        }
        if (workspace.isArchived()) {
            throw new WorkspaceException(ApiErrorCode.WORKSPACE_ARCHIVED);
        }
        return workspace;
    }

    /** 按当前主体读取工作区，但允许读取已归档工作区的详情和历史。 */
    public WorkspaceConfiguration requireWorkspace(
            AuthenticatedUser actor, UUID workspaceId) {
        WorkspaceConfiguration workspace = workspaceRepository
                .findByPlatformIdAndId(platformId(), workspaceId)
                .orElseThrow(() -> new WorkspaceException(ApiErrorCode.NOT_FOUND));
        var project = actor.isPlatformAdmin()
                ? projectRepository.findByPlatformIdAndIdAndDeletedFalse(
                        platformId(), workspace.getProjectId())
                : projectRepository.findByPlatformIdAndOwnerIdAndIdAndDeletedFalse(
                        platformId(), actor.id(), workspace.getProjectId());
        if (project.isEmpty()) {
            throw new WorkspaceException(ApiErrorCode.NOT_FOUND);
        }
        return workspace;
    }

    /**
     * 读取当前平台标识。
     *
     * @return 当前平台标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     */
    private String platformId() {
        return platformProperties.getPlatformId();
    }
}
