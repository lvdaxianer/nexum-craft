package com.nexumcraft.platform.workspace.service;

import java.util.UUID;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.web.CodingDiffLineResponse;
import com.nexumcraft.platform.workspace.web.CodingFileRequest;
import com.nexumcraft.platform.workspace.web.CodingFileResponse;
import com.nexumcraft.platform.workspace.web.CodingTerminalLineResponse;
import com.nexumcraft.platform.workspace.web.CodingTerminalRequest;
import com.nexumcraft.platform.workspace.web.CodingWorkspaceResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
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

    /** 保留无 outbox 依赖的测试构造方式。 */
    public CodingWorkspaceService(
            PlatformProperties platformProperties,
            WorkspaceRepository workspaceRepository,
            WorkspaceAuditService auditService,
            WorkspaceAccessPolicy accessPolicy) {
        this(platformProperties, workspaceRepository, auditService, accessPolicy, null);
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
    @Autowired
    public CodingWorkspaceService(
            PlatformProperties platformProperties,
            WorkspaceRepository workspaceRepository,
            WorkspaceAuditService auditService,
            WorkspaceAccessPolicy accessPolicy,
            WorkspaceSyncService syncService) {
        this.platformProperties = platformProperties;
        this.workspaceRepository = workspaceRepository;
        this.auditService = auditService;
        this.accessPolicy = accessPolicy;
        this.syncService = syncService;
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
        try {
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

    private void enqueueFileChange(UUID workspaceId, Path root, String relativePath) {
        if (syncService != null) {
            syncService.enqueueFileChange(platformProperties.getPlatformId(), workspaceId, root,
                    relativePath, com.nexumcraft.platform.workspace.domain.WorkspaceSyncOperation.UPSERT);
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
        try {
            Process process = new ProcessBuilder(tokens)
                    .directory(root.toFile())
                    .redirectErrorStream(true)
                    .start();
            boolean finished = process.waitFor(10, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new WorkspaceException(ApiErrorCode.CONFLICT, java.util.Map.of("reason", "终端命令执行超时"));
            }
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            List<CodingTerminalLineResponse> lines = terminalLines(output, process.exitValue());
            auditService.record(actor, "CODING_TERMINAL_EXECUTED", workspaceId,
                    "command=" + tokens.getFirst() + ",exitCode=" + process.exitValue());
            return lines;
        } catch (IOException exception) {
            throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new WorkspaceException(ApiErrorCode.CONFLICT, java.util.Map.of("reason", "终端命令被中断"));
        }
    }

    private List<CodingFileResponse> listFiles(Path root) {
        try (var paths = Files.walk(root)) {
            return paths.filter(path -> !path.equals(root))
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
        if (!directory) {
            try {
                if (Files.size(path) <= MAX_FILE_BYTES) {
                    content = Files.readString(path, StandardCharsets.UTF_8);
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
                saveStatus);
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
        if (relativePath == null || relativePath.isBlank()) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR);
        }
        Path requested = Path.of(relativePath);
        if (requested.isAbsolute()) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR);
        }
        Path target = root.resolve(requested).normalize();
        if (!target.startsWith(root)) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR);
        }
        return target;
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
