package com.nexumcraft.platform.session.service;

import java.util.UUID;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.model.domain.ModelConfiguration;
import com.nexumcraft.platform.model.domain.ModelType;
import com.nexumcraft.platform.model.repository.ModelConfigurationRepository;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.service.ProjectException;
import com.nexumcraft.platform.project.service.ProjectTemplateSessionProvisioner;
import com.nexumcraft.platform.project.service.ProjectRepositoryConfigurationService;
import com.nexumcraft.platform.project.web.ProjectRepositoryResponse;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.session.domain.SessionBinding;
import com.nexumcraft.platform.session.repository.SessionBindingRepository;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.service.PlatformRootService;
import com.nexumcraft.platform.workspace.service.WorkspacePathBoundary;
import com.nexumcraft.platform.workspace.service.WorkspaceAccessPolicy;
import com.nexumcraft.platform.workspace.service.WorkspaceSessionPromptRenderer.RepositoryContext;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 提供工作区会话的幂等创建、恢复和归档能力。 */
@Service
public class SessionBindingService {
    private final PlatformProperties platformProperties;
    private final ProjectRepository projectRepository;
    private final WorkspaceRepository workspaceRepository;
    private final ModelConfigurationRepository modelRepository;
    private final SessionBindingRepository bindingRepository;
    private final WorkspaceAccessPolicy accessPolicy;
    private final ProjectTemplateSessionProvisioner templateSessionProvisioner;
    private final ProjectRepositoryConfigurationService repositoryConfigurationService;
    private final NexumSessionGateway sessionGateway;

    public SessionBindingService(
            PlatformProperties platformProperties,
            ProjectRepository projectRepository,
            WorkspaceRepository workspaceRepository,
            ModelConfigurationRepository modelRepository,
            SessionBindingRepository bindingRepository,
            WorkspaceAccessPolicy accessPolicy,
            ProjectTemplateSessionProvisioner templateSessionProvisioner,
            ProjectRepositoryConfigurationService repositoryConfigurationService,
            NexumSessionGateway sessionGateway) {
        this.platformProperties = platformProperties;
        this.projectRepository = projectRepository;
        this.workspaceRepository = workspaceRepository;
        this.modelRepository = modelRepository;
        this.bindingRepository = bindingRepository;
        this.accessPolicy = accessPolicy;
        this.templateSessionProvisioner = templateSessionProvisioner;
        this.repositoryConfigurationService = repositoryConfigurationService;
        this.sessionGateway = sessionGateway;
    }

    @Transactional
    public SessionBinding getOrCreate(AuthenticatedUser actor, UUID workspaceId) {
        accessPolicy.requireActiveWorkspace(actor, workspaceId);
        return bindingRepository.findByPlatformIdAndWorkspaceId(actor.platformId(), workspaceId)
                .map(binding -> reconcile(actor, workspaceId, binding))
                .orElseGet(() -> create(actor, workspaceId));
    }

    @Transactional
    public SessionBinding archive(AuthenticatedUser actor, UUID workspaceId) {
        accessPolicy.requireActiveWorkspace(actor, workspaceId);
        SessionBinding binding = getRequired(actor, workspaceId);
        binding.archive();
        return bindingRepository.save(binding);
    }

    /** 恢复已归档的工作区会话绑定，重复恢复保持活动状态。 */
    @Transactional
    public SessionBinding restore(AuthenticatedUser actor, UUID workspaceId) {
        accessPolicy.requireActiveWorkspace(actor, workspaceId);
        SessionBinding binding = getRequired(actor, workspaceId);
        binding.markActive();
        return bindingRepository.save(binding);
    }

    @Transactional
    public void recordEventSequence(AuthenticatedUser actor, UUID workspaceId, long sequence) {
        accessPolicy.requireActiveWorkspace(actor, workspaceId);
        bindingRepository.advanceEventSequence(actor.platformId(), workspaceId, sequence);
    }

    public SessionBinding getRequired(AuthenticatedUser actor, UUID workspaceId) {
        return bindingRepository.findByPlatformIdAndWorkspaceId(actor.platformId(), workspaceId)
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
    }

    /** 在项目会话真正提交 Prompt 前，按绑定的模型 ID 同步当前密钥。 */
    public void syncRuntimeModels(AuthenticatedUser actor, UUID workspaceId) {
        SessionBinding binding = getRequired(actor, workspaceId);
        WorkspaceConfiguration workspace = workspaceRepository
                .findByPlatformIdAndId(actor.platformId(), workspaceId)
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
        ModelConfiguration text = enabledModel(
                actor.platformId(), binding.getTextModelId(), ModelType.TEXT_GENERATION);
        ModelConfiguration multimodal = enabledModel(
                actor.platformId(), binding.getMultimodalModelId(), ModelType.MULTIMODAL);
        Path root = new PlatformRootService(platformProperties.getRootDirectory()).ensureUsable();
        Path workspaceDirectory = new WorkspacePathBoundary(root.toString())
                .workspaceDirectory(binding.getProjectId().toString(), workspaceId.toString());
        sessionGateway.syncModels(new NexumSessionRequest(
                actor.platformId(), actor.id(), binding.getProjectId(), workspaceId,
                binding.getScenario(), text.getId(), multimodal.getId(), workspaceDirectory,
                workspace.getName(), workspace.getType(), null, null));
    }

    /** 返回当前工作区对应的 Git 来源准备状态。 */
    @Transactional(readOnly = true)
    public List<ProjectRepositoryResponse> repositories(AuthenticatedUser actor, UUID workspaceId) {
        accessPolicy.requireActiveWorkspace(actor, workspaceId);
        WorkspaceConfiguration workspace = workspaceRepository
                .findByPlatformIdAndId(actor.platformId(), workspaceId)
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
        ProjectConfiguration project = projectRepository
                .findByPlatformIdAndIdAndDeletedFalse(actor.platformId(), workspace.getProjectId())
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
        return repositoryConfigurationService.responses(project, workspace.getBranch());
    }

    private SessionBinding create(AuthenticatedUser actor, UUID workspaceId) {
        accessPolicy.requireActiveWorkspace(actor, workspaceId);
        WorkspaceConfiguration workspace = workspaceRepository
                .findByPlatformIdAndId(actor.platformId(), workspaceId)
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
        ProjectConfiguration project = projectRepository
                .findByPlatformIdAndIdAndDeletedFalse(actor.platformId(), workspace.getProjectId())
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
        ModelConfiguration text = enabledModel(actor.platformId(), project.getTextModelId(), ModelType.TEXT_GENERATION);
        ModelConfiguration multimodal = enabledModel(
                actor.platformId(), project.getMultimodalModelId(), ModelType.MULTIMODAL);
        Path root = new PlatformRootService(platformProperties.getRootDirectory()).ensureUsable();
        Path workspaceDirectory = new WorkspacePathBoundary(root.toString())
                .workspaceDirectory(project.getId().toString(), workspace.getId().toString());
        ProjectTemplateSessionProvisioner.PreparedCapabilities capabilities =
                templateSessionProvisioner.prepare(project.getId(), workspaceDirectory);
        NexumSessionResult session = templateSessionProvisioner.ensureSession(new NexumSessionRequest(
                actor.platformId(), actor.id(), project.getId(), workspace.getId(), project.getScenario(),
                text.getId(), multimodal.getId(), workspaceDirectory, workspace.getName(),
                workspace.getType(), capabilities.projectPrompt(), null,
                List.of(),
                repositoryContexts(project, workspace)), Optional.empty(), capabilities);
        return bindingRepository.saveAndFlush(new SessionBinding(
                actor.platformId(), project.getId(), workspace.getId(), project.getScenario(),
                session.sessionId(), text.getId(), multimodal.getId(), modelSnapshot(text, multimodal),
                session.lastEventSequence()));
    }

    private SessionBinding reconcile(AuthenticatedUser actor, UUID workspaceId, SessionBinding binding) {
        accessPolicy.requireActiveWorkspace(actor, workspaceId);
        WorkspaceConfiguration workspace = workspaceRepository
                .findByPlatformIdAndId(actor.platformId(), workspaceId)
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
        ProjectConfiguration project = projectRepository
                .findByPlatformIdAndIdAndDeletedFalse(actor.platformId(), workspace.getProjectId())
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
        ModelConfiguration text = enabledModel(actor.platformId(), project.getTextModelId(), ModelType.TEXT_GENERATION);
        ModelConfiguration multimodal = enabledModel(
                actor.platformId(), project.getMultimodalModelId(), ModelType.MULTIMODAL);
        Path root = new PlatformRootService(platformProperties.getRootDirectory()).ensureUsable();
        Path workspaceDirectory = new WorkspacePathBoundary(root.toString())
                .workspaceDirectory(project.getId().toString(), workspace.getId().toString());
        ProjectTemplateSessionProvisioner.PreparedCapabilities capabilities =
                templateSessionProvisioner.prepare(project.getId(), workspaceDirectory);
        templateSessionProvisioner.ensureSession(new NexumSessionRequest(
                actor.platformId(), actor.id(), project.getId(), workspace.getId(), project.getScenario(),
                text.getId(), multimodal.getId(), workspaceDirectory, workspace.getName(),
                workspace.getType(), capabilities.projectPrompt(), null,
                List.of(),
                repositoryContexts(project, workspace)),
                Optional.of(new NexumSessionResult(binding.getSessionId(), binding.getLastEventSequence())), capabilities);
        return binding;
    }

    private ModelConfiguration enabledModel(String platformId, UUID modelId, ModelType expectedType) {
        ModelConfiguration model = modelRepository.findByPlatformIdAndId(platformId, modelId)
                .orElseThrow(() -> new ProjectException(ApiErrorCode.PROJECT_MODEL_INVALID));
        if (!model.isEnabled() || model.getType() != expectedType) {
            throw new ProjectException(ApiErrorCode.PROJECT_MODEL_INVALID);
        }
        return model;
    }

    private String modelSnapshot(ModelConfiguration text, ModelConfiguration multimodal) {
        return "{\"text\":{\"id\":" + text.getId() + ",\"model\":\""
                + text.getModel() + "\"},\"multimodal\":{\"id\":" + multimodal.getId()
                + ",\"model\":\"" + multimodal.getModel() + "\"}}";
    }

    private List<RepositoryContext> repositoryContexts(
            ProjectConfiguration project, WorkspaceConfiguration workspace) {
        return repositoryConfigurationService.responses(project, workspace.getBranch()).stream()
                .map(repository -> new RepositoryContext(
                        repository.source(), repository.purpose(), repository.branch(),
                        repository.directoryName(), repository.status()))
                .toList();
    }
}
