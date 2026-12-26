package com.nexumcraft.platform.workspace.service;

import java.util.UUID;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.identity.service.GitCommitIdentityResolver;
import com.nexumcraft.platform.workspace.web.CodingDiffLineResponse;
import com.nexumcraft.platform.workspace.web.CodingFileRequest;
import com.nexumcraft.platform.workspace.web.CodingFileDeleteResponse;
import com.nexumcraft.platform.workspace.web.CodingFileResponse;
import com.nexumcraft.platform.workspace.web.CodingTerminalLineResponse;
import com.nexumcraft.platform.workspace.web.CodingTerminalRequest;
import com.nexumcraft.platform.workspace.web.CodingWorkspaceResponse;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.FileVisitResult;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

/** 受平台范围和 workspace root 约束的 Coding 文件与终端服务。 */
@Service
public class CodingWorkspaceService {
    private static final long MAX_FILE_BYTES = 1_000_000;
    private static final int MAX_OUTPUT_CHARS = 16_000;
    private static final Set<String> ALLOWED_COMMANDS = Set.of(
            "pwd", "ls", "git", "npm", "pnpm", "mvn");

    private final PlatformProperties platformProperties;
    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceAuditService auditService;
    private final WorkspaceAccessPolicy accessPolicy;
    private final WorkspaceSyncService syncService;
    private final PlatformUserRepository userRepository;
    private final GitCommitIdentityResolver identityResolver;
    private final WorkspaceCopyOnWriteStorage copyOnWriteStorage;
    private final WorkspaceRuntimeIsolationService runtimeIsolation;

    /** 保留无 outbox 依赖的测试构造方式。 */
    public CodingWorkspaceService(
            PlatformProperties platformProperties,
            WorkspaceRepository workspaceRepository,
            WorkspaceAuditService auditService,
            WorkspaceAccessPolicy accessPolicy) {
        this(platformProperties, workspaceRepository, auditService, accessPolicy, null, null, null, null, null);
    }

    /**
     * 创建接入同步 outbox 的 Coding 工作区服务。
     *
     * @param platformProperties 平台配置
     * @param workspaceRepository 工作区仓储
     * @param auditService 审计服务
     * @param accessPolicy 工作区访问策略
     * @param syncService 同步 outbox 服务
     */
    public CodingWorkspaceService(
            PlatformProperties platformProperties,
            WorkspaceRepository workspaceRepository,
            WorkspaceAuditService auditService,
            WorkspaceAccessPolicy accessPolicy,
            WorkspaceSyncService syncService) {
        this(platformProperties, workspaceRepository, auditService, accessPolicy, syncService, null, null, null, null);
    }

    /** 创建带提交人身份解析能力的 Coding 工作区服务。 */
    @Autowired
    public CodingWorkspaceService(
            PlatformProperties platformProperties,
            WorkspaceRepository workspaceRepository,
            WorkspaceAuditService auditService,
            WorkspaceAccessPolicy accessPolicy,
            WorkspaceSyncService syncService,
            PlatformUserRepository userRepository,
            GitCommitIdentityResolver identityResolver,
            WorkspaceCopyOnWriteStorage copyOnWriteStorage,
            WorkspaceRuntimeIsolationService runtimeIsolation) {
        this.platformProperties = platformProperties;
        this.workspaceRepository = workspaceRepository;
        this.auditService = auditService;
        this.accessPolicy = accessPolicy;
        this.syncService = syncService;
        this.userRepository = userRepository;
        this.identityResolver = identityResolver;
        this.copyOnWriteStorage = copyOnWriteStorage;
        this.runtimeIsolation = runtimeIsolation;
    }

    @Transactional(readOnly = true)
    public CodingWorkspaceResponse get(AuthenticatedUser actor, UUID workspaceId) {
        Path root = root(findWorkspace(workspaceId));
        return new CodingWorkspaceResponse(listFiles(root), List.of(), List.of());
    }

    @Transactional
    public CodingFileResponse saveFile(
            AuthenticatedUser actor, UUID workspaceId, String ignoredFileId, CodingFileRequest request) {
        Path root = root(accessPolicy.requireActiveWorkspace(actor, workspaceId));
        Path target = resolve(root, request.path());
        if (Files.isDirectory(target)) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR);
        }
        ensureEditable(target, request.content());
        try {
            if (copyOnWriteStorage != null && Files.exists(target)) copyOnWriteStorage.prepareForWrite(target);
            Files.createDirectories(target.getParent());
            Files.writeString(target, request.content(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
            enqueueFileChange(workspaceId, root, request.path());
            CodingFileResponse saved = toFileResponse(root, target, "saved");
            auditService.record(actor, "CODING_FILE_SAVED", workspaceId, "path=" + request.path());
            return saved;
        } catch (IOException exception) {
            throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
        }
    }

    /**
     * 删除工作区根目录内的文件或目录。
     *
     * @param actor 当前主体
     * @param workspaceId 工作区标识
     * @param fileId 服务端返回的相对路径 ID
     * @return 删除结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-19
     */
    @Transactional
    public CodingFileDeleteResponse deleteFile(
            AuthenticatedUser actor, UUID workspaceId, String fileId) {
        Path root = root(accessPolicy.requireActiveWorkspace(actor, workspaceId));
        Path target = resolve(root, decodeFileId(fileId));
        if (target.equals(root) || !Files.exists(target) || Files.isSymbolicLink(target)) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR);
        }
        if (Files.isDirectory(target) && containsHiddenRepository(target)) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR);
        }
        List<String> deletedPaths = collectPaths(root, target);
        try {
            Files.walkFileTree(target, new DeleteVisitor());
            deletedPaths.forEach(path -> enqueueFileDeletion(workspaceId, root, path));
            auditService.record(actor, "CODING_FILE_DELETED", workspaceId,
                    "path=" + root.relativize(target).toString().replace('\\', '/'));
            return new CodingFileDeleteResponse(true);
        } catch (IOException exception) {
            throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
        }
    }

    private void enqueueFileChange(UUID workspaceId, Path root, String relativePath) {
        if (syncService != null) {
            syncService.enqueueFileChange(platformProperties.getPlatformId(), workspaceId, root,
                    relativePath, com.nexumcraft.platform.workspace.domain.WorkspaceSyncOperation.UPSERT);
        }
    }

    private void enqueueFileDeletion(UUID workspaceId, Path root, String relativePath) {
        if (syncService != null) {
            syncService.enqueueFileChange(platformProperties.getPlatformId(), workspaceId, root,
                    relativePath, com.nexumcraft.platform.workspace.domain.WorkspaceSyncOperation.DELETE);
        }
    }

    @Transactional
    public List<CodingTerminalLineResponse> runTerminal(
            AuthenticatedUser actor, UUID workspaceId, CodingTerminalRequest request) {
        WorkspaceConfiguration workspace = accessPolicy.requireActiveWorkspace(actor, workspaceId);
        Path root = root(workspace);
        List<String> tokens = tokenize(request.command());
        if (tokens.isEmpty() || !ALLOWED_COMMANDS.contains(tokens.getFirst())
                || tokens.stream().anyMatch(this::isUnsafeToken)) {
            throw new WorkspaceException(ApiErrorCode.FORBIDDEN, java.util.Map.of("reason", "终端命令不在允许列表中"));
        }
        tokens = decorateCommitCommand(actor, tokens);
        WorkspaceRuntimeIsolationService.RuntimeContext runtime = runtimeIsolation == null
                ? null : runtimeIsolation.prepare(workspaceId, root);
        Process process = null;
        try {
            ProcessBuilder processBuilder = new ProcessBuilder(tokens)
                    .directory(root.toFile())
                    .redirectErrorStream(true);
            if (runtime != null) {
                processBuilder.environment().putAll(runtime.environment());
            }
            process = processBuilder.start();
            if (runtimeIsolation != null) runtimeIsolation.registerProcess(workspaceId, process);
            boolean finished = process.waitFor(10, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new WorkspaceException(ApiErrorCode.CONFLICT, java.util.Map.of("reason", "终端命令执行超时"));
            }
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (runtimeIsolation != null) runtimeIsolation.appendLog(workspaceId, "terminal", output);
            List<CodingTerminalLineResponse> lines = terminalLines(output, process.exitValue());
            auditService.record(actor, "CODING_TERMINAL_EXECUTED", workspaceId,
                    "command=" + tokens.getFirst() + ",exitCode=" + process.exitValue());
            return lines;
        } catch (IOException exception) {
            throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new WorkspaceException(ApiErrorCode.CONFLICT, java.util.Map.of("reason", "终端命令被中断"));
        } finally {
            if (runtimeIsolation != null && process != null) runtimeIsolation.unregisterProcess(workspaceId, process);
        }
    }

    private List<String> decorateCommitCommand(AuthenticatedUser actor, List<String> tokens) {
        if (tokens.size() < 2 || !"git".equals(tokens.getFirst())
                || !tokens.subList(1, tokens.size()).contains("commit")) {
            return tokens;
        }
        if (userRepository == null || identityResolver == null) {
            throw new com.nexumcraft.platform.identity.service.GitCommitIdentityException(
                    ApiErrorCode.GIT_COMMIT_IDENTITY_REQUIRED);
        }
        PlatformUser user = userRepository.findByPlatformIdAndId(
                        platformProperties.getPlatformId(), actor.id())
                .orElseThrow(() -> new com.nexumcraft.platform.identity.service.GitCommitIdentityException(
                        ApiErrorCode.GIT_COMMIT_IDENTITY_REQUIRED));
        GitCommitIdentityResolver.Identity identity = identityResolver.resolve(
                new GitCommitIdentityResolver.Sources(
                        user.getGitName(), user.getGitEmail(), user.getDisplayName(), user.getEmail()));
        return GitCommitCommandDecorator.decorate(tokens, identity);
    }

    private List<CodingFileResponse> listFiles(Path root) {
        try (var paths = Files.walk(root)) {
            return paths.filter(path -> !path.equals(root))
                    .filter(path -> !isHiddenRepositoryPath(root, path))
                    .filter(path -> !Files.isSymbolicLink(path))
                    .sorted(Comparator.comparing(path -> root.relativize(path).toString()))
                    .map(path -> toFileResponse(root, path, "saved"))
                    .toList();
        } catch (IOException exception) {
            throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
        }
    }

    private CodingFileResponse toFileResponse(Path root, Path path, String saveStatus) {
        String relativePath = root.relativize(path).toString().replace(path.getFileSystem().getSeparator(), "/");
        boolean directory = Files.isDirectory(path);
        String content = null;
        boolean binary = false;
        if (!directory) {
            try {
                binary = isBinary(path);
                if (!binary) {
                    content = decodeText(path);
                }
            } catch (IOException exception) {
                throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
            }
        }
        return new CodingFileResponse(
                fileId(relativePath),
                path.getFileName().toString(),
                relativePath,
                directory ? "folder" : "file",
                directory ? null : language(path.getFileName().toString()),
                content,
                saveStatus,
                binary);
    }

    private void ensureEditable(Path target, String content) {
        if (content.getBytes(StandardCharsets.UTF_8).length > MAX_FILE_BYTES
                || (Files.exists(target) && isBinary(target))) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR);
        }
    }

    private boolean isBinary(Path path) {
        try {
            if (Files.size(path) > MAX_FILE_BYTES) {
                return true;
            }
            decode(Files.readAllBytes(path));
            return false;
        } catch (CharacterCodingException exception) {
            return true;
        } catch (IOException exception) {
            throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
        }
    }

    private String decodeText(Path path) throws IOException {
        try {
            return decode(Files.readAllBytes(path));
        } catch (CharacterCodingException exception) {
            throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
        }
    }

    private String decode(byte[] content) throws CharacterCodingException {
        return StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(content)).toString();
    }

    private List<CodingTerminalLineResponse> terminalLines(String output, int exitCode) {
        List<CodingTerminalLineResponse> lines = new ArrayList<>();
        String bounded = output.length() > MAX_OUTPUT_CHARS
                ? output.substring(0, MAX_OUTPUT_CHARS) + "\n…输出已截断"
                : output;
        bounded.lines().filter(line -> !line.isBlank()).forEach(line -> lines.add(
                new CodingTerminalLineResponse("terminal-output-" + lines.size(), "output", line)));
        String type = exitCode == 0 ? "success" : "error";
        String message = exitCode == 0 ? "✓ 命令执行完成" : "命令执行失败，退出码 " + exitCode;
        lines.add(new CodingTerminalLineResponse("terminal-result", type, message));
        return lines;
    }

    private List<String> tokenize(String command) {
        return command == null ? List.of() : List.of(command.trim().split("\\s+"));
    }

    private boolean isUnsafeToken(String token) {
        return token.isBlank()
                || token.length() > 128
                || !token.matches("[A-Za-z0-9_./:@+\\-]+")
                || token.contains("..")
                || token.startsWith("/");
    }

    private Path root(WorkspaceConfiguration workspace) {
        Path root = Path.of(workspace.getPath()).toAbsolutePath().normalize();
        Path platformRoot = new PlatformRootService(platformProperties.getRootDirectory()).ensureUsable();
        if (!root.startsWith(platformRoot) || !Files.isDirectory(root)) {
            throw new WorkspaceException(ApiErrorCode.NOT_FOUND);
        }
        return root;
    }

    private Path resolve(Path root, String relativePath) {
        try {
            if (relativePath == null || relativePath.isBlank()) {
                throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR);
            }
            Path requested = Path.of(relativePath);
            if (requested.isAbsolute() || relativePath.contains("\\")) {
                throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR);
            }
            Path target = root.resolve(requested).normalize();
            if (!target.startsWith(root) || isHiddenRepositoryPath(root, target)) {
                throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR);
            }
            ensureSafeTarget(root, target);
            return target;
        } catch (java.nio.file.InvalidPathException exception) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR);
        }
    }

    private void ensureSafeTarget(Path root, Path target) {
        try {
            Path current = root;
            for (int index = root.getNameCount(); index < target.getNameCount(); index++) {
                current = current.resolve(target.getName(index));
                rejectSymbolicLink(current);
                if (!Files.exists(current)) {
                    break;
                }
            }
            Path existing = current;
            if (!Files.exists(existing)) {
                existing = existing.getParent();
            }
            if (existing != null && !existing.toRealPath().startsWith(root.toRealPath())) {
                throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR);
            }
        } catch (IOException exception) {
            throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
        }
    }

    private void rejectSymbolicLink(Path path) {
        if (Files.isSymbolicLink(path)) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR);
        }
    }

    private boolean isHiddenRepositoryPath(Path root, Path path) {
        Path relative = root.relativize(path);
        for (Path segment : relative) {
            if (segment.toString().equals(".git") || segment.toString().equals(".nexum-runtime")) {
                return true;
            }
        }
        return false;
    }

    private String decodeFileId(String fileId) {
        try {
            return new String(Base64.getUrlDecoder().decode(fileId), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException exception) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR);
        }
    }

    private List<String> collectPaths(Path root, Path target) {
        List<String> paths = new ArrayList<>();
        try {
            Files.walkFileTree(target, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) {
                    paths.add(relative(root, file));
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult postVisitDirectory(Path directory, IOException exception) {
                    paths.add(relative(root, directory));
                    return FileVisitResult.CONTINUE;
                }
            });
            return paths;
        } catch (IOException exception) {
            throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
        }
    }

    private boolean containsHiddenRepository(Path directory) {
        try (var paths = Files.walk(directory)) {
            return paths.anyMatch(path -> !path.equals(directory)
                    && isHiddenRepositoryPath(directory, path));
        } catch (IOException exception) {
            throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
        }
    }

    private String relative(Path root, Path path) {
        return root.relativize(path).toString()
                .replace(path.getFileSystem().getSeparator(), "/");
    }

    private final class DeleteVisitor extends SimpleFileVisitor<Path> {
        @Override
        public FileVisitResult visitFile(Path file, BasicFileAttributes attributes)
                throws IOException {
            Files.delete(file);
            return FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult postVisitDirectory(Path directory, IOException exception)
                throws IOException {
            if (exception != null) {
                throw exception;
            }
            Files.delete(directory);
            return FileVisitResult.CONTINUE;
        }
    }

    private WorkspaceConfiguration findWorkspace(UUID id) {
        return workspaceRepository.findByPlatformIdAndId(platformProperties.getPlatformId(), id)
                .orElseThrow(() -> new WorkspaceException(ApiErrorCode.NOT_FOUND));
    }

    private String fileId(String relativePath) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(relativePath.getBytes(StandardCharsets.UTF_8));
    }

    private String language(String name) {
        int dot = name.lastIndexOf('.');
        if (dot < 0) return "text";
        return switch (name.substring(dot + 1).toLowerCase()) {
            case "vue" -> "vue";
            case "ts", "tsx" -> "typescript";
            case "js", "jsx" -> "javascript";
            case "json" -> "json";
            case "md" -> "markdown";
            case "java" -> "java";
            case "css", "scss" -> "css";
            default -> "text";
        };
    }
}
