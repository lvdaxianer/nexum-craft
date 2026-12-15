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
        NexumSessionRequest sessionRequest = new NexumSessionRequest(
                actor.platformId(), actor.id(), null, workspace.getId(), ProjectScenario.CUSTOM,
                models.text().getId(), models.multimodal().getId(), directory,
                workspace.getName(), ProjectType.FOLDER, null, request.sessionPrompt());
        return translate(() -> sessionGateway.getOrCreate(sessionRequest));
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

    @Override
    public void cleanup(
            AuthenticatedUser actor, ConversationSessionWorkspace workspace, String runtimeSessionId) {
        if (runtimeSessionId != null && !runtimeSessionId.isBlank()) {
            try {
                sessionGateway.delete(runtimeSessionId);
            } catch (RuntimeException ignored) {
                // 清理链继续删除本地副本，避免 Runtime 重试失败阻断元数据补偿。
            }
        }
        deleteDirectory(workspace.getPath());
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

    private Path checkedPath(String path) {
        if (path == null || path.isBlank()) throw unavailable("会话工作区路径缺失");
        return Path.of(path).toAbsolutePath().normalize();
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

    private void deletePath(Path path) {
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // 继续删除其他副本路径。
        }
    }

    private ProvisionedSession translate(SessionSupplier supplier) {
        try {
            NexumSessionResult result = supplier.get();
            if (result == null || result.sessionId() == null || result.sessionId().isBlank()) {
                throw unavailable("Runtime 返回的会话缺少 id");
            }
            return new ProvisionedSession(result.sessionId());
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
}
