package com.nexumcraft.platform.project.service;

import java.util.UUID;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.model.domain.ModelConfiguration;
import com.nexumcraft.platform.model.domain.ModelType;
import com.nexumcraft.platform.model.repository.ModelConfigurationRepository;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.domain.ProjectProvisioning;
import com.nexumcraft.platform.project.domain.ProjectProvisioningStatus;
import com.nexumcraft.platform.project.repository.ProjectProvisioningRepository;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.project.web.ProjectProvisionRequest;
import com.nexumcraft.platform.project.web.ProjectProvisionResponse;
import com.nexumcraft.platform.project.web.ProjectRepositoryResponse;
import com.nexumcraft.platform.session.domain.SessionBinding;
import com.nexumcraft.platform.session.repository.SessionBindingRepository;
import com.nexumcraft.platform.session.service.NexumSessionRequest;
import com.nexumcraft.platform.session.service.NexumSessionResult;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceTask;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceTaskRepository;
import com.nexumcraft.platform.workspace.service.PlatformRootService;
import com.nexumcraft.platform.workspace.service.WorkspacePathBoundary;
import com.nexumcraft.platform.workspace.service.WorkspaceSessionPromptRenderer.RepositoryContext;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 一次性创建项目、首个工作区、资源目录和首个 Nexum 会话。 */
@Service
public class ProjectProvisioningService {
    private static final String INITIALIZE_TASK_KEY = "workspace-initialize";

    private final PlatformProperties platformProperties;
    private final ProjectRepository projectRepository;
    private final ProjectProvisioningRepository provisioningRepository;
    private final ModelConfigurationRepository modelRepository;
    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceTaskRepository taskRepository;
    private final SessionBindingRepository sessionBindingRepository;
    private final ProjectAuditService projectAuditService;
    private final ProjectTemplateSnapshotService snapshotService;
    private final ProjectTemplateSessionProvisioner templateSessionProvisioner;
    private final ProjectRepositoryConfigurationService repositoryConfigurationService;
    private final GitSourcePreparationService sourcePreparationService;

    public ProjectProvisioningService(
            PlatformProperties platformProperties,
            ProjectRepository projectRepository,
            ProjectProvisioningRepository provisioningRepository,
            ModelConfigurationRepository modelRepository,
            WorkspaceRepository workspaceRepository,
            WorkspaceTaskRepository taskRepository,
            SessionBindingRepository sessionBindingRepository,
            ProjectAuditService projectAuditService,
            ProjectTemplateSnapshotService snapshotService,
            ProjectTemplateSessionProvisioner templateSessionProvisioner,
            ProjectRepositoryConfigurationService repositoryConfigurationService,
            GitSourcePreparationService sourcePreparationService) {
        this.platformProperties = platformProperties;
        this.projectRepository = projectRepository;
        this.provisioningRepository = provisioningRepository;
        this.modelRepository = modelRepository;
        this.workspaceRepository = workspaceRepository;
        this.taskRepository = taskRepository;
        this.sessionBindingRepository = sessionBindingRepository;
        this.projectAuditService = projectAuditService;
        this.snapshotService = snapshotService;
        this.templateSessionProvisioner = templateSessionProvisioner;
        this.repositoryConfigurationService = repositoryConfigurationService;
        this.sourcePreparationService = sourcePreparationService;
    }

    @Transactional
    public ProjectProvisionResponse provision(AuthenticatedUser actor, ProjectProvisionRequest request) {
        String platformId = actor.platformId();
        String idempotencyKey = request.idempotencyKey().trim();
        String fingerprint = fingerprint(request);
        List<ProjectRepositoryConfigurationService.RepositorySpec> repositories = repositoryConfigurationService
                .resolve(request.type(), request.source(), request.repositories());
        ProjectProvisioning existing = provisioningRepository
                .findByPlatformIdAndIdempotencyKey(platformId, idempotencyKey)
                .orElse(null);
        if (existing != null) {
            if (!existing.getRequestFingerprint().equals(fingerprint)) {
                throw new ProjectException(ApiErrorCode.IDEMPOTENCY_CONFLICT);
            }
            if (existing.getStatus() == ProjectProvisioningStatus.FAILED) {
                return retrySessionBinding(actor, request, existing);
            }
            return response(existing, workspacePath(existing));
        }

        Path root = new PlatformRootService(platformProperties.getRootDirectory()).ensureUsable();
        WorkspacePathBoundary boundary = new WorkspacePathBoundary(root.toString());
        ModelPair models = validateModels(platformId, request.textModelId(), request.multimodalModelId());
        ensureUniqueName(platformId, request.name().trim());

        ProjectProvisioning provisioning = provisioningRepository.saveAndFlush(
                new ProjectProvisioning(platformId, idempotencyKey, fingerprint));
        provisioning.checkpoint(ProjectProvisioningStatus.VALIDATING, null, null);
        provisioningRepository.saveAndFlush(provisioning);

        ProjectConfiguration project = projectRepository.saveAndFlush(new ProjectConfiguration(
                platformId, actor.id(), request.name().trim(), request.description().trim(), request.scenario(),
                request.type(), repositories.isEmpty() ? request.source().trim() : repositories.get(0).source(),
                models.text().getId(), models.multimodal().getId()));
        repositoryConfigurationService.replace(project, repositories);
        snapshotService.cloneForProject(platformId, project, new ProjectTemplateSnapshotService.ProjectTemplateSelection(
                request.templateId(), request.templateVersion(), request.promptId(), request.skillIds()));
        projectRepository.saveAndFlush(project);
        provisioning.checkpoint(ProjectProvisioningStatus.PROJECT_CREATED, project.getId(), null);
        provisioningRepository.saveAndFlush(provisioning);

        Path temporaryWorkspace = root.resolve(".pending-" + provisioning.getId()).normalize();
        WorkspaceConfiguration workspace = workspaceRepository.saveAndFlush(new WorkspaceConfiguration(
                platformId, project.getId(), project.getName(), request.type(),
                request.type() == com.nexumcraft.platform.project.domain.ProjectType.GIT
                        ? (request.branch().isBlank() ? "main" : request.branch().trim())
                        : "无 Git 分支",
                temporaryWorkspace.toString(), List.of()));
        Path workspaceDirectory = boundary.workspaceDirectory(
                project.getId().toString(), workspace.getId().toString());
        workspace.assignPath(workspaceDirectory.toString());
        workspaceRepository.saveAndFlush(workspace);
        provisioning.checkpoint(ProjectProvisioningStatus.WORKSPACE_CREATED,
                project.getId(), workspace.getId());
        provisioningRepository.saveAndFlush(provisioning);

        Path references = boundary.referencesDirectory(project.getId().toString(), workspace.getId().toString());
        createDirectory(references);
        for (String referenceSlot : List.of("raw", "prd", "openspec", "design", "api", "assets")) {
            createDirectory(references.resolve(referenceSlot));
        }
        createDirectory(boundary.artifactsDirectory(project.getId().toString(), workspace.getId().toString()));
        createDirectory(boundary.otherDirectory(
                project.getId().toString(), workspace.getId().toString()));
        if (request.type() == com.nexumcraft.platform.project.domain.ProjectType.GIT) {
            createDirectory(boundary.gitDirectory(project.getId().toString(), workspace.getId().toString()));
        }
        taskRepository.saveAndFlush(new WorkspaceTask(
                platformId, workspace.getId(), INITIALIZE_TASK_KEY, "初始化工作区"));
        provisioning.checkpoint(ProjectProvisioningStatus.REFERENCES_READY,
                project.getId(), workspace.getId());
        if (request.type() == com.nexumcraft.platform.project.domain.ProjectType.GIT) {
            GitSourcePreparationResult sourceResult = sourcePreparationService.prepare(
                    actor, project, workspaceDirectory);
            if (!sourceResult.allReady()) {
                provisioning.fail("SOURCE_PREPARATION_FAILED", "部分 Git 来源准备失败", true);
                provisioningRepository.saveAndFlush(provisioning);
                return response(provisioning, workspaceDirectory.toString());
            }
        }
        provisioning.checkpoint(ProjectProvisioningStatus.SOURCE_READY,
                project.getId(), workspace.getId());
        provisioningRepository.saveAndFlush(provisioning);

        try {
            return bindSession(actor, request, provisioning, project, workspace, models, workspaceDirectory);
        } catch (ProjectException exception) {
            provisioning.fail(exception.getErrorCode().code(), exception.getMessage(), true);
            provisioningRepository.saveAndFlush(provisioning);
            return response(provisioning, workspaceDirectory.toString());
        }
    }

    @Transactional(readOnly = true)
    public ProjectProvisionResponse latest(AuthenticatedUser actor, UUID projectId) {
        findProject(actor, projectId);
        ProjectProvisioning provisioning = provisioningRepository
                .findTopByPlatformIdAndProjectIdOrderByIdDesc(actor.platformId(), projectId)
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
        return response(provisioning, workspacePath(provisioning));
    }

    private ProjectProvisionResponse retrySessionBinding(
            AuthenticatedUser actor, ProjectProvisionRequest request, ProjectProvisioning provisioning) {
        Path root = new PlatformRootService(platformProperties.getRootDirectory()).ensureUsable();
        WorkspacePathBoundary boundary = new WorkspacePathBoundary(root.toString());
        ModelPair models = validateModels(actor.platformId(), request.textModelId(), request.multimodalModelId());
        ProjectConfiguration project = findProject(actor, provisioning.getProjectId());
        List<ProjectRepositoryConfigurationService.RepositorySpec> repositories = repositoryConfigurationService
                .resolve(request.type(), request.source(), request.repositories());
        if (!repositoryConfigurationService.hasStoredConfigurations(project)) {
            repositoryConfigurationService.replace(project, repositories);
        }
        WorkspaceConfiguration workspace = workspaceRepository.findByPlatformIdAndId(
                        actor.platformId(), provisioning.getWorkspaceId())
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
        Path workspaceDirectory = boundary.workspaceDirectory(
                project.getId().toString(), workspace.getId().toString());
        if (request.type() == com.nexumcraft.platform.project.domain.ProjectType.GIT) {
            GitSourcePreparationResult sourceResult = sourcePreparationService.prepare(
                    actor, project, workspaceDirectory);
            if (!sourceResult.allReady()) {
                provisioning.fail("SOURCE_PREPARATION_FAILED", "部分 Git 来源准备失败", true);
                provisioningRepository.saveAndFlush(provisioning);
                return response(provisioning, workspaceDirectory.toString());
            }
        }
        try {
            return bindSession(actor, request, provisioning, project, workspace, models, workspaceDirectory);
        } catch (ProjectException exception) {
            provisioning.fail(exception.getErrorCode().code(), exception.getMessage(), true);
            provisioningRepository.saveAndFlush(provisioning);
            return response(provisioning, workspaceDirectory.toString());
        }
    }

    private ProjectConfiguration findProject(AuthenticatedUser actor, UUID projectId) {
        var project = actor.isPlatformAdmin()
                ? projectRepository.findByPlatformIdAndIdAndDeletedFalse(actor.platformId(), projectId)
                : projectRepository.findByPlatformIdAndOwnerIdAndIdAndDeletedFalse(
                        actor.platformId(), actor.id(), projectId);
        return project.orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
    }

    private ProjectProvisionResponse bindSession(
            AuthenticatedUser actor,
            ProjectProvisionRequest request,
            ProjectProvisioning provisioning,
            ProjectConfiguration project,
            WorkspaceConfiguration workspace,
            ModelPair models,
            Path workspaceDirectory) {
        ProjectTemplateSessionProvisioner.PreparedCapabilities capabilities =
                templateSessionProvisioner.prepare(project.getId(), workspaceDirectory);
        Optional<SessionBinding> existingBinding = sessionBindingRepository
                .findByPlatformIdAndWorkspaceId(actor.platformId(), workspace.getId());
        NexumSessionRequest sessionRequest = new NexumSessionRequest(
                        actor.platformId(), actor.id(), project.getId(), workspace.getId(), request.scenario(),
                        models.text().getId(), models.multimodal().getId(), workspaceDirectory,
                        workspace.getName(), workspace.getType(),
                        capabilities.projectPrompt(), null,
                        List.of(),
                        repositoryContexts(project, workspace));
        NexumSessionResult session = templateSessionProvisioner.ensureSession(
                sessionRequest,
                existingBinding.map(binding -> new NexumSessionResult(
                        binding.getSessionId(), binding.getLastEventSequence())), capabilities);
        if (existingBinding.isEmpty()) {
            sessionBindingRepository.saveAndFlush(new SessionBinding(
                    actor.platformId(), project.getId(), workspace.getId(), request.scenario(), session.sessionId(),
                    models.text().getId(), models.multimodal().getId(), modelSnapshot(models),
                    session.lastEventSequence()));
        }
        provisioning.bindSession(session.sessionId());
        provisioning.ready();
        provisioningRepository.saveAndFlush(provisioning);
        projectAuditService.record(actor, "PROJECT_PROVISIONED", project.getId(),
                "scenario=" + request.scenario().value() + ",sessionId=" + session.sessionId());
        return response(provisioning, workspaceDirectory.toString());
    }

    private ModelPair validateModels(String platformId, UUID textModelId, UUID multimodalModelId) {
        ModelConfiguration text = modelRepository.findByPlatformIdAndId(platformId, textModelId)
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
        ModelConfiguration multimodal = modelRepository.findByPlatformIdAndId(platformId, multimodalModelId)
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
        if (text.getType() != ModelType.TEXT_GENERATION || multimodal.getType() != ModelType.MULTIMODAL
                || !text.isEnabled() || !multimodal.isEnabled()) {
            throw new ProjectException(ApiErrorCode.PROJECT_MODEL_INVALID);
        }
        return new ModelPair(text, multimodal);
    }

    private void ensureUniqueName(String platformId, String name) {
        if (projectRepository.findByPlatformIdAndNameIgnoreCaseAndDeletedFalse(platformId, name).isPresent()) {
            throw new ProjectException(ApiErrorCode.CONFLICT, Map.of("field", "name"));
        }
    }

    private String modelSnapshot(ModelPair models) {
        return "{\"text\":{\"id\":" + models.text().getId()
                + ",\"model\":\"" + models.text().getModel()
                + "\",\"provider\":\"" + models.text().getProvider().name()
                + "\",\"contextWindow\":" + models.text().getContextWindow()
                + "},\"multimodal\":{\"id\":" + models.multimodal().getId()
                + ",\"model\":\"" + models.multimodal().getModel()
                + "\",\"provider\":\"" + models.multimodal().getProvider().name()
                + "\",\"contextWindow\":" + models.multimodal().getContextWindow() + "}}";
    }

    private List<RepositoryContext> repositoryContexts(
            ProjectConfiguration project, WorkspaceConfiguration workspace) {
        return repositoryConfigurationService.responses(project, workspace.getBranch()).stream()
                .map(repository -> new RepositoryContext(
                        repository.source(), repository.purpose(), repository.branch(),
                        repository.directoryName(), repository.status()))
                .toList();
    }

    private String fingerprint(ProjectProvisionRequest request) {
        String value = String.join("|", request.name().trim(), request.description().trim(),
                request.scenario().value(), request.type().value(), request.source().trim(), request.branch().trim(),
                request.textModelId().toString(), request.multimodalModelId().toString(),
                String.valueOf(request.templateId()), String.valueOf(request.templateVersion()),
                String.valueOf(request.promptId()),
                request.skillIds().stream().map(UUID::toString).sorted().toList().toString(),
                request.repositories().stream()
                        .map(repository -> String.join("~", repository.source(),
                                String.valueOf(repository.purpose()), repository.branch()))
                        .toList().toString());
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 不可用", exception);
        }
    }

    private void createDirectory(Path path) {
        try {
            Files.createDirectories(path);
        } catch (IOException exception) {
            throw new ProjectException(ApiErrorCode.ROOT_UNAVAILABLE);
        }
    }

    private String workspacePath(ProjectProvisioning provisioning) {
        if (provisioning.getProjectId() == null || provisioning.getWorkspaceId() == null
                || platformProperties.getRootDirectory() == null) {
            return null;
        }
        return new WorkspacePathBoundary(platformProperties.getRootDirectory())
                .workspaceDirectory(provisioning.getProjectId().toString(), provisioning.getWorkspaceId().toString())
                .toString();
    }

    /** 返回初始化结果并附带项目的有效多仓库配置。 */
    private ProjectProvisionResponse response(ProjectProvisioning provisioning, String workspacePath) {
        List<ProjectRepositoryResponse> repositories = provisioning.getProjectId() == null
                ? List.of()
                : projectRepository.findById(provisioning.getProjectId())
                        .map(project -> repositoryConfigurationService.responses(
                                project, legacyBranch(provisioning)))
                        .orElse(List.of());
        return ProjectProvisionResponse.from(provisioning, workspacePath, repositories);
    }

    private String legacyBranch(ProjectProvisioning provisioning) {
        return provisioning.getWorkspaceId() == null ? "main"
                : workspaceRepository.findByPlatformIdAndId(provisioning.getPlatformId(), provisioning.getWorkspaceId())
                        .map(WorkspaceConfiguration::getBranch).orElse("main");
    }

    private record ModelPair(ModelConfiguration text, ModelConfiguration multimodal) {
    }
}
