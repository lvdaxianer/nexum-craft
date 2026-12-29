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
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 提供工作区会话的幂等创建、恢复和归档能力。 */
@Service
public class SessionBindingService {
    private static final Logger LOG = LoggerFactory.getLogger(SessionBindingService.class);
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
        NexumSessionRequest request = new NexumSessionRequest(
                actor.platformId(), actor.id(), project.getId(), workspace.getId(), project.getScenario(),
                text.getId(), multimodal.getId(), workspaceDirectory, workspace.getName(),
                workspace.getType(), capabilities.projectPrompt(), null,
                List.of(),
                repositoryContexts(project, workspace));
        try {
            templateSessionProvisioner.ensureSession(request,
                    Optional.of(new NexumSessionResult(binding.getSessionId(), binding.getLastEventSequence())),
                    capabilities);
        } catch (NexumSessionMissingException exception) {
            return recoverMissingSession(new MissingSessionContext(
                    actor, workspaceId, binding, request, capabilities));
        }
        return binding;
    }

    /**
     * 为明确缺失的 Runtime Session 创建替代会话并尝试条件替换平台绑定。
     *
     * @param context 缺失 Session 恢复所需的受控上下文
     * @return 恢复后的唯一工作区绑定
     * @author lvdaxianer@yeah.net
     * @date 2026-12-29
     */
    private SessionBinding recoverMissingSession(MissingSessionContext context) {
        NexumSessionResult replacement = templateSessionProvisioner.ensureSession(
                context.request(), Optional.empty(), context.capabilities());
        try {
            return replaceOrReuseBinding(new BindingReplacement(
                    context.actor().platformId(), context.workspaceId(),
                    context.binding().getSessionId(), replacement.sessionId()));
        } catch (ProjectException exception) {
            cleanupReplacement(replacement.sessionId());
            throw exception;
        } catch (RuntimeException exception) {
            cleanupReplacement(replacement.sessionId());
            throw new ProjectException(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE,
                    Map.of("reason", "工作区会话恢复失败，请重试"));
        }
    }

    /**
     * 以旧 Session ID 做 compare-and-set，决定当前请求是赢家还是并发落败者。
     *
     * @param replacement 平台绑定替换参数
     * @return 当前有效的工作区绑定
     * @author lvdaxianer@yeah.net
     * @date 2026-12-29
     */
    private SessionBinding replaceOrReuseBinding(BindingReplacement replacement) {
        int replaced = bindingRepository.replaceRuntimeSessionIfCurrent(
                replacement.platformId(), replacement.workspaceId(),
                replacement.expectedSessionId(), replacement.replacementSessionId());
        // 条件更新成功时，重新读取清空缓存后的绑定，确保响应使用新 Session 和零游标。
        if (replaced == 1) {
            return bindingRepository.findByPlatformIdAndWorkspaceId(
                            replacement.platformId(), replacement.workspaceId())
                    .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
        }
        // 条件更新失败表示并发请求已先完成恢复，当前请求的 Session 只能作为孤儿清理。
        cleanupReplacement(replacement.replacementSessionId());
        return bindingRepository.findByPlatformIdAndWorkspaceId(
                        replacement.platformId(), replacement.workspaceId())
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
    }

    /**
     * 尽力删除未能成为平台绑定的 Runtime Session，不覆盖已确定的恢复结果。
     *
     * @param sessionId 待清理的 Runtime Session ID
     * @author lvdaxianer@yeah.net
     * @date 2026-12-29
     */
    private void cleanupReplacement(String sessionId) {
        try {
            sessionGateway.delete(sessionId);
        } catch (RuntimeException exception) {
            LOG.warn("Nexum missing-session recovery cleanup failed sessionId={}", sessionId, exception);
        }
    }

    private record MissingSessionContext(
            AuthenticatedUser actor,
            UUID workspaceId,
            SessionBinding binding,
            NexumSessionRequest request,
            ProjectTemplateSessionProvisioner.PreparedCapabilities capabilities) {
    }

    private record BindingReplacement(
            String platformId, UUID workspaceId, String expectedSessionId, String replacementSessionId) {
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
