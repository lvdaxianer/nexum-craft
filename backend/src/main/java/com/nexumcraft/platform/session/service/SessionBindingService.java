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
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.session.domain.SessionBinding;
import com.nexumcraft.platform.session.repository.SessionBindingRepository;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.service.PlatformRootService;
import com.nexumcraft.platform.workspace.service.WorkspacePathBoundary;
import com.nexumcraft.platform.workspace.service.WorkspaceAccessPolicy;
import java.nio.file.Path;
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
    private final NexumSessionGateway sessionGateway;
    private final WorkspaceAccessPolicy accessPolicy;

    public SessionBindingService(
            PlatformProperties platformProperties,
            ProjectRepository projectRepository,
            WorkspaceRepository workspaceRepository,
            ModelConfigurationRepository modelRepository,
            SessionBindingRepository bindingRepository,
            NexumSessionGateway sessionGateway,
            WorkspaceAccessPolicy accessPolicy) {
        this.platformProperties = platformProperties;
        this.projectRepository = projectRepository;
        this.workspaceRepository = workspaceRepository;
        this.modelRepository = modelRepository;
        this.bindingRepository = bindingRepository;
        this.sessionGateway = sessionGateway;
        this.accessPolicy = accessPolicy;
    }

    @Transactional
    public SessionBinding getOrCreate(AuthenticatedUser actor, UUID workspaceId) {
        accessPolicy.requireActiveWorkspace(workspaceId);
        return bindingRepository.findByPlatformIdAndWorkspaceId(actor.platformId(), workspaceId)
                .orElseGet(() -> create(actor, workspaceId));
    }

    @Transactional
    public SessionBinding archive(AuthenticatedUser actor, UUID workspaceId) {
        accessPolicy.requireActiveWorkspace(workspaceId);
        SessionBinding binding = getRequired(actor, workspaceId);
        binding.archive();
        return bindingRepository.save(binding);
    }

    @Transactional
    public void recordEventSequence(AuthenticatedUser actor, UUID workspaceId, long sequence) {
        accessPolicy.requireActiveWorkspace(workspaceId);
        SessionBinding binding = getRequired(actor, workspaceId);
        binding.recordEventSequence(sequence);
        bindingRepository.save(binding);
    }

    public SessionBinding getRequired(AuthenticatedUser actor, UUID workspaceId) {
        return bindingRepository.findByPlatformIdAndWorkspaceId(actor.platformId(), workspaceId)
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
    }

    private SessionBinding create(AuthenticatedUser actor, UUID workspaceId) {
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
        NexumSessionResult session = sessionGateway.getOrCreate(new NexumSessionRequest(
                actor.platformId(), actor.id(), project.getId(), workspace.getId(), project.getScenario(),
                text.getId(), multimodal.getId(), workspaceDirectory, workspace.getName(),
                workspace.getType(), project.getPromptSnapshot(), null));
        return bindingRepository.saveAndFlush(new SessionBinding(
                actor.platformId(), project.getId(), workspace.getId(), project.getScenario(),
                session.sessionId(), text.getId(), multimodal.getId(), modelSnapshot(text, multimodal),
                session.lastEventSequence()));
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
}
