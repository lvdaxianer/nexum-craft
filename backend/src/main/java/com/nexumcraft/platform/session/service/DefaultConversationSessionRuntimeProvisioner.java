package com.nexumcraft.platform.session.service;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.model.domain.ModelConfiguration;
import com.nexumcraft.platform.model.domain.ModelType;
import com.nexumcraft.platform.model.repository.ModelConfigurationRepository;
import com.nexumcraft.platform.project.domain.ProjectScenario;
import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.project.service.ProjectException;
import com.nexumcraft.platform.session.domain.ConversationSessionWorkspace;
import com.nexumcraft.platform.workspace.service.PlatformRootService;
import com.nexumcraft.platform.workspace.service.WorkspacePathBoundary;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** 为独立快速会话准备物理工作区、默认模型和 Nexum Runtime Session。 */
@Service
public class DefaultConversationSessionRuntimeProvisioner
        implements ConversationSessionRuntimeProvisioner {
    private final PlatformProperties platformProperties;
    private final ModelConfigurationRepository modelRepository;
    private final NexumSessionGateway sessionGateway;

    public DefaultConversationSessionRuntimeProvisioner(
            PlatformProperties platformProperties,
            ModelConfigurationRepository modelRepository,
            NexumSessionGateway sessionGateway) {
        this.platformProperties = platformProperties;
        this.modelRepository = modelRepository;
        this.sessionGateway = sessionGateway;
    }

    @Override
    public ProvisionedSession provision(
            AuthenticatedUser actor, ConversationSessionWorkspace workspace,
            com.nexumcraft.platform.session.web.ConversationSessionCreateRequest request) {
        Path directory = sessionDirectory(workspace);
        prepareDirectory(directory);
        workspace.assignPath(directory.toString());
        ModelPair models = defaultModels(actor.platformId());
        NexumSessionRequest sessionRequest = buildRequest(actor, workspace, request.sessionPrompt(),
                models.text().getId(), models.multimodal().getId());
        return translate(() -> sessionGateway.getOrCreate(sessionRequest), models);
    }

    @Override
    public ProvisionedSession fork(
            AuthenticatedUser actor, ConversationSessionWorkspace sourceWorkspace,
            ConversationSessionWorkspace targetWorkspace, String sourceRuntimeSessionId) {
        Path source = checkedPath(sourceWorkspace.getPath());
        Path target = sessionDirectory(targetWorkspace);
        copyDirectory(source, target);
        targetWorkspace.assignPath(target.toString());
        return translate(() -> sessionGateway.fork(
                sourceRuntimeSessionId, target, targetWorkspace.getName()));
    }

    /**
     * 读取当前启用模型并同步到 Runtime，供已有快速会话继续执行。
     *
     * @param actor 当前操作者
     * @param workspace 受控快速会话工作区
     * @author lvdaxianer@yeah.net
     * @date 2026-12-28
     */
    @Override
    public ModelSelection syncCurrentModels(
            AuthenticatedUser actor, ConversationSessionWorkspace workspace,
            UUID textModelId, UUID multimodalModelId) {
        ModelPair models = modelsFor(actor.platformId(), textModelId, multimodalModelId);
        sessionGateway.syncModels(buildRequest(actor, workspace, null,
                models.text().getId(), models.multimodal().getId()));
        return new ModelSelection(models.text().getId(), models.multimodal().getId());
    }

    @Override
    public void cleanup(
            AuthenticatedUser actor, ConversationSessionWorkspace workspace, String runtimeSessionId) {
        Path directory = cleanupPath(workspace);
        RuntimeException runtimeFailure = null;
        if (runtimeSessionId != null && !runtimeSessionId.isBlank()) {
            try {
                sessionGateway.cancel(runtimeSessionId);
                sessionGateway.delete(runtimeSessionId);
            } catch (RuntimeException exception) {
                runtimeFailure = exception;
            }
        }
        RuntimeException localFailure = null;
        try {
            deleteDirectoryOrThrow(directory);
        } catch (RuntimeException exception) {
            localFailure = exception;
        }
        if (runtimeFailure != null) throw runtimeFailure;
        if (localFailure != null) throw localFailure;
    }

    /**
     * 校验会话工作区是当前会话的受控目录。
     *
     * @param workspace 待清理工作区
     * @return 已规范化的受控目录
     * @author lvdaxianer@yeah.net
     * @date 2026-12-18
     */
    private Path cleanupPath(ConversationSessionWorkspace workspace) {
        Path expected = sessionDirectory(workspace);
        Path actual = checkedPath(workspace.getPath());
        if (!actual.equals(expected) || Files.isSymbolicLink(actual)) {
            throw new ConversationSessionException(
                    ApiErrorCode.PATH_OUT_OF_BOUND, Map.of("reason", "会话工作区路径不受平台管理"));
        }
        return actual;
    }

    private Path sessionDirectory(ConversationSessionWorkspace workspace) {
        Path root = new PlatformRootService(platformProperties.getRootDirectory()).ensureUsable();
        return new WorkspacePathBoundary(root.toString()).sessionDirectory(workspace.getId().toString());
    }

    private ModelPair defaultModels(String platformId) {
        ModelConfiguration text = modelRepository
                .findFirstByPlatformIdAndTypeAndEnabledTrueOrderByIdAsc(
                        platformId, ModelType.TEXT_GENERATION)
                .orElseThrow(() -> unavailable("平台没有启用的文本模型"));
        ModelConfiguration multimodal = modelRepository
                .findFirstByPlatformIdAndTypeAndEnabledTrueOrderByIdAsc(
                        platformId, ModelType.MULTIMODAL)
                .orElseThrow(() -> unavailable("平台没有启用的多模态模型"));
        return new ModelPair(text, multimodal);
    }

    private ModelPair modelsFor(String platformId, UUID textModelId, UUID multimodalModelId) {
        if (textModelId == null || multimodalModelId == null) return defaultModels(platformId);
        return new ModelPair(
                enabledModel(platformId, textModelId, ModelType.TEXT_GENERATION),
                enabledModel(platformId, multimodalModelId, ModelType.MULTIMODAL));
    }

    private ModelConfiguration enabledModel(String platformId, UUID id, ModelType type) {
        ModelConfiguration model = modelRepository.findByPlatformIdAndId(platformId, id)
                .orElseThrow(() -> unavailable("会话绑定的模型不存在"));
        if (!model.isEnabled() || model.getType() != type) {
            throw unavailable("会话绑定的模型不可用");
        }
        return model;
    }

    /**
     * 根据当前平台模型构造 Runtime 受控请求。
     *
     * @param actor 当前操作者
     * @param workspace 快速会话工作区
     * @param userPrompt 会话初始用户提示词
     * @return Runtime 会话请求
     * @author lvdaxianer@yeah.net
     * @date 2026-12-28
     */
    private NexumSessionRequest buildRequest(
            AuthenticatedUser actor, ConversationSessionWorkspace workspace, String userPrompt) {
        ModelPair models = defaultModels(actor.platformId());
        return buildRequest(actor, workspace, userPrompt,
                models.text().getId(), models.multimodal().getId());
    }

    private NexumSessionRequest buildRequest(
            AuthenticatedUser actor, ConversationSessionWorkspace workspace, String userPrompt,
            UUID textModelId, UUID multimodalModelId) {
        return new NexumSessionRequest(
                actor.platformId(), actor.id(), null, workspace.getId(), ProjectScenario.CUSTOM,
                textModelId, multimodalModelId, sessionDirectory(workspace),
                workspace.getName(), ProjectType.FOLDER, null, userPrompt);
    }

    private Path checkedPath(String path) {
        if (path == null || path.isBlank()) throw unavailable("会话工作区路径缺失");
        Path root = new PlatformRootService(platformProperties.getRootDirectory()).ensureUsable();
        Path normalized = Path.of(path).toAbsolutePath().normalize();
        if (!normalized.startsWith(root) || normalized.equals(root)) {
            throw new ConversationSessionException(
                    ApiErrorCode.PATH_OUT_OF_BOUND, Map.of("reason", "会话工作区路径越过平台边界"));
        }
        return normalized;
    }

    private void prepareDirectory(Path directory) {
        try {
            Files.createDirectories(directory);
            for (String child : List.of("references", "artifacts", "git", "other")) {
                Files.createDirectories(directory.resolve(child));
            }
        } catch (IOException | SecurityException exception) {
            throw unavailable("会话工作区不可用");
        }
    }

    private void copyDirectory(Path source, Path target) {
        if (!Files.isDirectory(source)) throw unavailable("源会话工作区不存在");
        try (var paths = Files.walk(source)) {
            paths.forEach(path -> copyPath(source, target, path));
        } catch (IOException | SecurityException | SessionCopyRuntimeException exception) {
            deleteDirectory(target.toString());
            throw unavailable("会话工作区复制失败");
        }
    }

    private void copyPath(Path source, Path target, Path path) {
        try {
            Path destination = target.resolve(source.relativize(path));
            if (Files.isDirectory(path)) Files.createDirectories(destination);
            else Files.copy(path, destination);
        } catch (IOException exception) {
            throw new SessionCopyRuntimeException(exception);
        }
    }

    private void deleteDirectory(String path) {
        if (path == null || path.isBlank()) return;
        try {
            Path directory = Path.of(path).toAbsolutePath().normalize();
            if (Files.exists(directory)) {
                try (var paths = Files.walk(directory)) {
                    paths.sorted(Comparator.reverseOrder()).forEach(this::deletePath);
                }
            }
        } catch (IOException | SecurityException ignored) {
            // 补偿由上层记录，删除失败不覆盖原始 Runtime 错误。
        }
    }

    /**
     * 删除工作区目录，并把删除失败转换为可重试的业务异常。
     *
     * @param directory 待删除目录
     * @author lvdaxianer@yeah.net
     * @date 2026-12-18
     */
    private void deleteDirectoryOrThrow(Path directory) {
        if (!Files.exists(directory)) return;
        try (var paths = Files.walk(directory)) {
            paths.sorted(Comparator.reverseOrder()).forEach(this::deletePathOrThrow);
        } catch (IOException | SecurityException exception) {
            throw unavailable("会话工作区清理失败");
        } catch (CleanupRuntimeException exception) {
            throw unavailable("会话工作区清理失败");
        }
    }

    /**
     * 删除单个工作区路径并保留失败原因。
     *
     * @param path 待删除路径
     * @author lvdaxianer@yeah.net
     * @date 2026-12-18
     */
    private void deletePathOrThrow(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException exception) {
            throw new CleanupRuntimeException(exception);
        }
    }

    private void deletePath(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // 继续删除其他副本路径。
        }
    }

    private ProvisionedSession translate(SessionSupplier supplier) {
        return translate(supplier, null);
    }

    private ProvisionedSession translate(SessionSupplier supplier, ModelPair models) {
        try {
            NexumSessionResult result = supplier.get();
            if (result == null || result.sessionId() == null || result.sessionId().isBlank()) {
                throw unavailable("Runtime 返回的会话缺少 id");
            }
            return models == null
                    ? new ProvisionedSession(result.sessionId())
                    : new ProvisionedSession(result.sessionId(),
                            models.text().getId(), models.multimodal().getId());
        } catch (ProjectException exception) {
            throw new ConversationSessionException(exception.getErrorCode(), exception.getDetails());
        } catch (ConversationSessionException exception) {
            throw exception;
        } catch (SessionCopyRuntimeException exception) {
            throw unavailable("会话工作区复制失败");
        } catch (RuntimeException exception) {
            throw unavailable("Runtime 会话创建失败");
        }
    }

    private ConversationSessionException unavailable(String reason) {
        return new ConversationSessionException(
                ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE, Map.of("reason", reason));
    }

    private interface SessionSupplier {
        NexumSessionResult get();
    }

    private record ModelPair(ModelConfiguration text, ModelConfiguration multimodal) {
    }

    private static final class SessionCopyRuntimeException extends RuntimeException {
        private SessionCopyRuntimeException(IOException cause) {
            super(cause);
        }
    }

    /**
     * 保存目录删除失败以便从流式遍历回调中抛出。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-18
     */
    private static final class CleanupRuntimeException extends RuntimeException {
        private CleanupRuntimeException(IOException cause) {
            super(cause);
        }
    }
}
