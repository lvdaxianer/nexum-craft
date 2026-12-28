package com.nexumcraft.platform.project.service;

import java.util.UUID;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.model.domain.ModelConfiguration;
import com.nexumcraft.platform.model.domain.ModelType;
import com.nexumcraft.platform.model.repository.ModelConfigurationRepository;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.repository.ProjectArchiveCount;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.project.repository.ProjectTemplateSnapshotRepository;
import com.nexumcraft.platform.project.web.ModelSummary;
import com.nexumcraft.platform.project.web.ProjectCardResponse;
import com.nexumcraft.platform.project.web.ProjectRequest;
import com.nexumcraft.platform.project.web.ProjectMetadataRequest;
import com.nexumcraft.platform.project.web.ProjectOptionResponse;
import com.nexumcraft.platform.project.web.ProjectResponse;
import com.nexumcraft.platform.project.web.ProjectSummaryResponse;
import com.nexumcraft.platform.workspace.service.PlatformRootService;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.repository.ProjectWorkspaceCount;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashMap;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.nexumcraft.platform.common.api.PageResponse;

/**
 * 项目管理事务服务。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
@Service
public class ProjectManagementService {
    private static final String PROJECT_CREATED = "PROJECT_CREATED";
    private static final String PROJECT_UPDATED = "PROJECT_UPDATED";
    private static final String PROJECT_DELETED = "PROJECT_DELETED";
    private static final String PROJECT_ARCHIVED = "PROJECT_ARCHIVED";
    private static final String PROJECT_RESTORED = "PROJECT_RESTORED";

    private final PlatformProperties platformProperties;
    private final ProjectRepository projectRepository;
    private final ModelConfigurationRepository modelRepository;
    private final WorkspaceRepository workspaceRepository;
    private final ProjectAuditService auditService;
    private final ProjectTemplateSnapshotService snapshotService;
    private final ProjectTemplateSnapshotRepository templateSnapshotRepository;
    private final ProjectRepositoryConfigurationService repositoryConfigurationService;

    public ProjectManagementService(
            PlatformProperties platformProperties,
            ProjectRepository projectRepository,
            ModelConfigurationRepository modelRepository,
            WorkspaceRepository workspaceRepository,
            ProjectAuditService auditService,
            ProjectTemplateSnapshotService snapshotService,
            ProjectTemplateSnapshotRepository templateSnapshotRepository,
            ProjectRepositoryConfigurationService repositoryConfigurationService) {
        this.platformProperties = platformProperties;
        this.projectRepository = projectRepository;
        this.modelRepository = modelRepository;
        this.workspaceRepository = workspaceRepository;
        this.auditService = auditService;
        this.snapshotService = snapshotService;
        this.templateSnapshotRepository = templateSnapshotRepository;
        this.repositoryConfigurationService = repositoryConfigurationService;
    }

    @Transactional(readOnly = true)
    public PageResponse<ProjectCardResponse> list(
            AuthenticatedUser actor, int page, int size, String keyword, boolean archived) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Pageable pageable = PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "id"));
        Page<ProjectConfiguration> projects = visibleProjects(actor, archived, keyword, pageable);
        List<ProjectCardResponse> responses = toCards(projects.getContent());
        return PageResponse.of(responses, safePage, safeSize, projects.getTotalElements());
    }

    @Transactional(readOnly = true)
    public ProjectSummaryResponse summary(AuthenticatedUser actor) {
        UUID ownerId = actor.isPlatformAdmin() ? null : actor.id();
        Map<Boolean, Long> counts = projectRepository
                .countByPlatformIdAndOptionalOwnerGroupedByArchived(platformId(), ownerId).stream()
                .collect(java.util.stream.Collectors.toMap(
                        ProjectArchiveCount::archived, ProjectArchiveCount::count));
        return new ProjectSummaryResponse(counts.getOrDefault(false, 0L), counts.getOrDefault(true, 0L));
    }

    /** 返回项目筛选器使用的轻量选项，不加载项目详情或关联资源。 */
    @Transactional(readOnly = true)
    public List<ProjectOptionResponse> options(AuthenticatedUser actor) {
        return actor.isPlatformAdmin()
                ? projectRepository.findOptionsByPlatformIdAndDeletedFalse(platformId())
                : projectRepository.findOptionsByPlatformIdAndOwnerIdAndDeletedFalse(
                        platformId(), actor.id());
    }

    @Transactional(readOnly = true)
    public ProjectResponse get(AuthenticatedUser actor, UUID id) {
        return toResponse(findProject(actor, id));
    }

    @Transactional
    public ProjectResponse create(AuthenticatedUser actor, ProjectRequest request) {
        new PlatformRootService(platformProperties.getRootDirectory()).ensureUsable();
        String name = request.name().trim();
        ensureUniqueName(null, name);
        ModelPair models = validateModels(request.textModelId(), request.multimodalModelId());
        List<ProjectRepositoryConfigurationService.RepositorySpec> repositories = repositoryConfigurationService
                .resolve(request.type(), request.source(), request.repositories());
        ProjectConfiguration project = projectRepository.saveAndFlush(new ProjectConfiguration(
                platformId(), actor.id(), name, request.description().trim(), request.scenario(), request.type(),
                repositories.isEmpty() ? request.source().trim() : repositories.get(0).source(),
                models.text().getId(), models.multimodal().getId()));
        repositoryConfigurationService.replace(project, repositories);
        snapshotService.cloneForProject(platformId(), project, new ProjectTemplateSnapshotService.ProjectTemplateSelection(
                request.templateId(), request.templateVersion(), request.promptId(), request.skillIds()));
        projectRepository.saveAndFlush(project);
        auditService.record(actor, PROJECT_CREATED, project.getId(),
                "textModelId=" + models.text().getId() + ",multimodalModelId=" + models.multimodal().getId());
        return toResponse(project, models);
    }

    @Transactional
    public ProjectResponse update(AuthenticatedUser actor, UUID id, ProjectRequest request) {
        ProjectConfiguration project = findProject(actor, id);
        ensureWritable(project);
        String name = request.name().trim();
        ensureUniqueName(id, name);
        ModelPair models = validateModels(request.textModelId(), request.multimodalModelId());
        List<ProjectRepositoryConfigurationService.RepositorySpec> repositories = repositoryConfigurationService
                .resolve(request.type(), request.source(), request.repositories());
        project.updateFields(
                name, request.description().trim(), request.scenario(), request.type(),
                repositories.isEmpty() ? request.source().trim() : repositories.get(0).source(),
                models.text().getId(), models.multimodal().getId());
        ProjectConfiguration saved = projectRepository.saveAndFlush(project);
        repositoryConfigurationService.replace(saved, repositories);
        auditService.record(actor, PROJECT_UPDATED, id,
                "textModelId=" + models.text().getId() + ",multimodalModelId=" + models.multimodal().getId());
        return toResponse(saved, models);
    }

    /**
     * 更新项目名称和描述，不重新校验或覆盖其它项目配置。
     *
     * @param actor 当前操作者
     * @param id 项目标识
     * @param request 项目资料请求
     * @return 更新后的项目
     * @author lvdaxianer@yeah.net
     * @date 2026-12-13
     */
    @Transactional
    public ProjectResponse updateMetadata(AuthenticatedUser actor, UUID id, ProjectMetadataRequest request) {
        ProjectConfiguration project = findProject(actor, id);
        ensureWritable(project);
        String name = request.name().trim();
        ensureUniqueName(id, name);
        project.updateMetadata(name, request.description().trim());
        ProjectConfiguration saved = projectRepository.saveAndFlush(project);
        auditService.record(actor, PROJECT_UPDATED, id, "metadata=true");
        return toResponse(saved);
    }

    @Transactional
    public void delete(AuthenticatedUser actor, UUID id) {
        ProjectConfiguration project = findProject(actor, id);
        if (!project.isArchived()) {
            throw new ProjectException(ApiErrorCode.PROJECT_ARCHIVE_REQUIRED);
        }
        project.markDeleted(actor.id());
        projectRepository.saveAndFlush(project);
        auditService.record(actor, PROJECT_DELETED, id,
                "logical=true,project=" + project.getName());
    }

    /**
     * 归档项目并级联归档其全部工作区。
     *
     * @param actor 当前操作者
     * @param id 项目标识
     * @return 已归档项目
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     */
    @Transactional
    public ProjectResponse archive(AuthenticatedUser actor, UUID id) {
        ProjectConfiguration project = findProject(actor, id);
        List<WorkspaceConfiguration> workspaces = workspaceRepository
                .findByPlatformIdAndProjectId(platformId(), id);
        if (!project.isArchived()) {
            project.archive();
            workspaces.forEach(WorkspaceConfiguration::archive);
            workspaceRepository.saveAll(workspaces);
            projectRepository.saveAndFlush(project);
        }
        auditService.record(actor, PROJECT_ARCHIVED, id, "workspaceCount="
                + workspaces.size());
        return toResponse(project);
    }

    /**
     * 恢复项目但保留工作区归档状态。
     *
     * @param actor 当前操作者
     * @param id 项目标识
     * @return 已恢复项目
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     */
    @Transactional
    public ProjectResponse restore(AuthenticatedUser actor, UUID id) {
        ProjectConfiguration project = findProject(actor, id);
        if (project.isArchived()) {
            project.restore();
            projectRepository.saveAndFlush(project);
        }
        auditService.record(actor, PROJECT_RESTORED, id, "workspacesRemainArchived=true");
        return toResponse(project);
    }

    private ProjectResponse toResponse(ProjectConfiguration project) {
        ModelConfiguration text = findModel(project.getTextModelId());
        ModelConfiguration multimodal = findModel(project.getMultimodalModelId());
        return ProjectResponse.from(project, ModelSummary.from(text), ModelSummary.from(multimodal),
                templateSnapshotRepository.findByProjectId(project.getId()).orElse(null),
                repositoryConfigurationService.responses(project, legacyBranch(project)));
    }

    private List<ProjectCardResponse> toCards(List<ProjectConfiguration> projects) {
        if (projects.isEmpty()) {
            return List.of();
        }
        List<UUID> projectIds = projects.stream().map(ProjectConfiguration::getId).toList();
        Map<UUID, Integer> workspaceCounts = new HashMap<>();
        for (ProjectWorkspaceCount count : workspaceRepository
                .countByPlatformIdAndProjectIdInGroupByProjectId(platformId(), projectIds)) {
            workspaceCounts.put(count.projectId(), Math.toIntExact(count.count()));
        }
        return projects.stream()
                .map(project -> ProjectCardResponse.from(
                        project, workspaceCounts.getOrDefault(project.getId(), 0)))
                .toList();
    }

    private ProjectResponse toResponse(ProjectConfiguration project, ModelPair models) {
        return ProjectResponse.from(
                project, ModelSummary.from(models.text()), ModelSummary.from(models.multimodal()),
                templateSnapshotRepository.findByProjectId(project.getId()).orElse(null),
                repositoryConfigurationService.responses(project, legacyBranch(project)));
    }

    private String legacyBranch(ProjectConfiguration project) {
        return workspaceRepository.findByPlatformIdAndProjectIdOrderByIdDesc(platformId(), project.getId())
                .stream().findFirst().map(WorkspaceConfiguration::getBranch).orElse("main");
    }

    private ProjectConfiguration findProject(AuthenticatedUser actor, UUID id) {
        var project = actor.isPlatformAdmin()
                ? projectRepository.findByPlatformIdAndIdAndDeletedFalse(platformId(), id)
                : projectRepository.findByPlatformIdAndOwnerIdAndIdAndDeletedFalse(
                        platformId(), actor.id(), id);
        return project
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
    }

    private Page<ProjectConfiguration> visibleProjects(
            AuthenticatedUser actor, boolean archived, String keyword, Pageable pageable) {
        String normalizedKeyword = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        return actor.isPlatformAdmin()
                ? projectRepository.findPageByPlatformIdAndArchived(
                        platformId(), archived, normalizedKeyword, pageable)
                : projectRepository.findPageByPlatformIdAndOwnerIdAndArchived(
                        platformId(), actor.id(), archived, normalizedKeyword, pageable);
    }

    private ModelConfiguration findModel(UUID id) {
        return modelRepository.findByPlatformIdAndId(platformId(), id)
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
    }

    private void ensureUniqueName(UUID currentId, String name) {
        projectRepository.findByPlatformIdAndNameIgnoreCaseAndDeletedFalse(platformId(), name)
                .filter(existing -> !existing.getId().equals(currentId))
                .ifPresent(existing -> {
                    throw new ProjectException(ApiErrorCode.CONFLICT, Map.of("field", "name"));
                });
    }

    private ModelPair validateModels(UUID textModelId, UUID multimodalModelId) {
        ModelConfiguration text = findModel(textModelId);
        ModelConfiguration multimodal = findModel(multimodalModelId);
        if (text.getType() != ModelType.TEXT_GENERATION
                || multimodal.getType() != ModelType.MULTIMODAL
                || !text.isEnabled() || !multimodal.isEnabled()) {
            throw new ProjectException(ApiErrorCode.PROJECT_MODEL_INVALID);
        }
        return new ModelPair(text, multimodal);
    }

    private String platformId() {
        return platformProperties.getPlatformId();
    }

    /**
     * 拒绝已归档项目的写操作。
     *
     * @param project 项目实体
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     */
    private void ensureWritable(ProjectConfiguration project) {
        if (project.isArchived()) {
            throw new ProjectException(ApiErrorCode.PROJECT_ARCHIVED);
        }
    }

    private record ModelPair(ModelConfiguration text, ModelConfiguration multimodal) {
    }
}
