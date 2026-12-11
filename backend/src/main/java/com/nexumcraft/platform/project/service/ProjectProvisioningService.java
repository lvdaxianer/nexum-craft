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
import com.nexumcraft.platform.project.domain.ProjectTemplateSnapshot;
import com.nexumcraft.platform.project.repository.ProjectTemplateSnapshotRepository;
import com.nexumcraft.platform.project.repository.ProjectTemplateSnapshotSkillRepository;
import com.nexumcraft.platform.project.repository.ProjectProvisioningRepository;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.project.web.ProjectProvisionRequest;
import com.nexumcraft.platform.project.web.ProjectProvisionResponse;
import com.nexumcraft.platform.session.domain.SessionBinding;
import com.nexumcraft.platform.session.repository.SessionBindingRepository;
import com.nexumcraft.platform.session.service.NexumSessionGateway;
import com.nexumcraft.platform.session.service.NexumSessionRequest;
import com.nexumcraft.platform.session.service.NexumSessionResult;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceTask;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceTaskRepository;
import com.nexumcraft.platform.workspace.service.PlatformRootService;
import com.nexumcraft.platform.workspace.service.WorkspacePathBoundary;
import com.nexumcraft.platform.workspace.service.WorkspaceSkillProvisioner;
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
    private final NexumSessionGateway sessionGateway;
    private final ProjectAuditService projectAuditService;
    private final ProjectTemplateSnapshotService snapshotService;
    private final ProjectTemplateSnapshotRepository templateSnapshotRepository;
    private final ProjectTemplateSnapshotSkillRepository templateSnapshotSkillRepository;
    private final WorkspaceSkillProvisioner skillProvisioner;

    public ProjectProvisioningService(
            PlatformProperties platformProperties,
            ProjectRepository projectRepository,
            ProjectProvisioningRepository provisioningRepository,
            ModelConfigurationRepository modelRepository,
            WorkspaceRepository workspaceRepository,
            WorkspaceTaskRepository taskRepository,
            SessionBindingRepository sessionBindingRepository,
            NexumSessionGateway sessionGateway,
            ProjectAuditService projectAuditService,
            ProjectTemplateSnapshotService snapshotService,
            ProjectTemplateSnapshotRepository templateSnapshotRepository,
            ProjectTemplateSnapshotSkillRepository templateSnapshotSkillRepository,
            WorkspaceSkillProvisioner skillProvisioner) {
        this.platformProperties = platformProperties;
        this.projectRepository = projectRepository;
        this.provisioningRepository = provisioningRepository;
        this.modelRepository = modelRepository;
        this.workspaceRepository = workspaceRepository;
        this.taskRepository = taskRepository;
        this.sessionBindingRepository = sessionBindingRepository;
        this.sessionGateway = sessionGateway;
        this.projectAuditService = projectAuditService;
        this.snapshotService = snapshotService;
        this.templateSnapshotRepository = templateSnapshotRepository;
        this.templateSnapshotSkillRepository = templateSnapshotSkillRepository;
        this.skillProvisioner = skillProvisioner;
    }

    @Transactional
    public ProjectProvisionResponse provision(AuthenticatedUser actor, ProjectProvisionRequest request) {
        String platformId = actor.platformId();
        String idempotencyKey = request.idempotencyKey().trim();
        String fingerprint = fingerprint(request);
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
            return ProjectProvisionResponse.from(existing, workspacePath(existing));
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
                platformId, request.name().trim(), request.description().trim(), request.scenario(),
                request.type(), request.source().trim(), models.text().getId(), models.multimodal().getId()));
        snapshotService.cloneForProject(platformId, project, new ProjectTemplateSnapshotService.ProjectTemplateSelection(
                request.templateId(), request.templateVersion(), request.promptId(), request.skillIds()));
        projectRepository.saveAndFlush(project);
        provisioning.checkpoint(ProjectProvisioningStatus.PROJECT_CREATED, project.getId(), null);
        provisioningRepository.saveAndFlush(provisioning);

        Path temporaryWorkspace = root.resolve(".pending-" + provisioning.getId()).normalize();
        WorkspaceConfiguration workspace = workspaceRepository.saveAndFlush(new WorkspaceConfiguration(
                platformId, project.getId(), project.getName(), request.type(),
                request.type() == com.nexumcraft.platform.project.domain.ProjectType.GIT ? "main" : "无 Git 分支",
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
        provisioning.checkpoint(ProjectProvisioningStatus.SOURCE_READY,
                project.getId(), workspace.getId());
        provisioningRepository.saveAndFlush(provisioning);

        try {
            return bindSession(actor, request, provisioning, project, workspace, models, workspaceDirectory);
        } catch (ProjectException exception) {
            provisioning.fail(exception.getErrorCode().code(), exception.getMessage(), true);
            provisioningRepository.saveAndFlush(provisioning);
            return ProjectProvisionResponse.from(provisioning, workspaceDirectory.toString());
        }
    }

    @Transactional(readOnly = true)
    public ProjectProvisionResponse latest(AuthenticatedUser actor, UUID projectId) {
        projectRepository.findByPlatformIdAndIdAndDeletedFalse(actor.platformId(), projectId)
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
        ProjectProvisioning provisioning = provisioningRepository
                .findTopByPlatformIdAndProjectIdOrderByIdDesc(actor.platformId(), projectId)
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
        return ProjectProvisionResponse.from(provisioning, workspacePath(provisioning));
    }

    private ProjectProvisionResponse retrySessionBinding(
            AuthenticatedUser actor, ProjectProvisionRequest request, ProjectProvisioning provisioning) {
        Path root = new PlatformRootService(platformProperties.getRootDirectory()).ensureUsable();
        WorkspacePathBoundary boundary = new WorkspacePathBoundary(root.toString());
        ModelPair models = validateModels(actor.platformId(), request.textModelId(), request.multimodalModelId());
        ProjectConfiguration project = projectRepository.findByPlatformIdAndIdAndDeletedFalse(
                        actor.platformId(), provisioning.getProjectId())
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
        WorkspaceConfiguration workspace = workspaceRepository.findByPlatformIdAndId(
                        actor.platformId(), provisioning.getWorkspaceId())
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
        Path workspaceDirectory = boundary.workspaceDirectory(
                project.getId().toString(), workspace.getId().toString());
        try {
            return bindSession(actor, request, provisioning, project, workspace, models, workspaceDirectory);
        } catch (ProjectException exception) {
            provisioning.fail(exception.getErrorCode().code(), exception.getMessage(), true);
            provisioningRepository.saveAndFlush(provisioning);
            return ProjectProvisionResponse.from(provisioning, workspaceDirectory.toString());
        }
    }

    private ProjectProvisionResponse bindSession(
            AuthenticatedUser actor,
            ProjectProvisionRequest request,
            ProjectProvisioning provisioning,
            ProjectConfiguration project,
            WorkspaceConfiguration workspace,
            ModelPair models,
            Path workspaceDirectory) {
        ProjectTemplateSnapshot snapshot = templateSnapshotRepository.findByProjectId(project.getId())
                .orElse(null);
        List<WorkspaceSkillProvisioner.SkillPackageRef> skillRefs = snapshot == null
                ? List.of()
                : templateSnapshotSkillRepository.findBySnapshotIdOrderBySortOrderAscIdAsc(snapshot.getId())
                        .stream()
                        .map(skill -> new WorkspaceSkillProvisioner.SkillPackageRef(
                                skill.getSkillName(), skill.getObjectKey()))
                        .toList();
        skillProvisioner.provision(workspaceDirectory, skillRefs);
        Optional<SessionBinding> existingBinding = sessionBindingRepository
                .findByPlatformIdAndWorkspaceId(actor.platformId(), workspace.getId());
        NexumSessionResult session = existingBinding
                .map(binding -> new NexumSessionResult(binding.getSessionId(), binding.getLastEventSequence()))
                .orElseGet(() -> sessionGateway.getOrCreate(new NexumSessionRequest(
                        actor.platformId(), actor.id(), project.getId(), workspace.getId(), request.scenario(),
                        models.text().getId(), models.multimodal().getId(), workspaceDirectory,
                        workspace.getName(), workspace.getType(),
                        snapshot == null ? null : snapshot.getPromptContent(), null)));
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
        return ProjectProvisionResponse.from(provisioning, workspaceDirectory.toString());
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

    private String fingerprint(ProjectProvisionRequest request) {
        String value = String.join("|", request.name().trim(), request.description().trim(),
                request.scenario().value(), request.type().value(), request.source().trim(),
                request.textModelId().toString(), request.multimodalModelId().toString(),
                String.valueOf(request.templateId()), String.valueOf(request.templateVersion()),
                String.valueOf(request.promptId()),
                request.skillIds().stream().map(UUID::toString).sorted().toList().toString());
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

    private record ModelPair(ModelConfiguration text, ModelConfiguration multimodal) {
    }
}
