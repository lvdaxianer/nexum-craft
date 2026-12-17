package com.nexumcraft.platform.workspace.service;

import java.util.UUID;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.web.TerminalExecRequest;
import com.nexumcraft.platform.workspace.web.TerminalExecResponse;
import com.nexumcraft.platform.workspace.web.TerminalUploadResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * 工作区终端：白名单命令解释器 + 虚拟根路径沙箱。
 *
 * <p>终端内的 "/" 即工作区目录，用户永远看不到物理平台根目录；
 * 所有路径先按虚拟路径归一化，映射物理路径后再做 realpath 前缀校验，防止符号链接逃逸。
 */
@Service
public class WorkspaceTerminalService {
    private static final int MAX_OUTPUT_CHARS = 64_000;
    private static final long MAX_READ_BYTES = 256_000;
    private static final long MAX_UPLOAD_BYTES = 50L * 1024 * 1024;
    private static final int MAX_FIND_RESULTS = 200;
    private static final int MAX_TREE_ENTRIES = 500;
    private static final int MAX_WALK_FILES = 20_000;

    private static final String RESET = "\u001B[0m";
    private static final String BLUE = "\u001B[34m";
    private static final String RED = "\u001B[31m";
    private static final String DIM = "\u001B[2m";

    private static final String HELP = """
            可用命令（仅在当前工作区内执行）：
              ls [-l] [路径]        列出目录内容
              cd [路径]             切换目录（无参数回到根）
              pwd                   显示当前虚拟路径
              cat <文件>            查看文本文件
              head/tail [-n N] <文件>  查看文件头部/尾部（N ≤ 500）
              tree [路径] [-L 深度]  目录树（默认深度 3）
              find [路径] -name <模式> 按名称查找（最多 200 条）
              du [-sh] [路径]       查看占用空间
              upload                上传文件到当前目录（也可点上方按钮或拖拽）
              clear                 清空终端（本地执行）
              help                  显示本帮助
            """;

    private final PlatformProperties platformProperties;
    private final WorkspaceAuditService auditService;
    private final WorkspaceAccessPolicy accessPolicy;
    private final WorkspaceSyncService syncService;

    /** 保留无 outbox 依赖的测试构造方式。 */
    public WorkspaceTerminalService(
            PlatformProperties platformProperties,
            WorkspaceAuditService auditService,
            WorkspaceAccessPolicy accessPolicy) {
        this(platformProperties, auditService, accessPolicy, null);
    }

    /**
     * 创建接入同步 outbox 的终端服务。
     *
     * @param platformProperties 平台配置
     * @param auditService 审计服务
     * @param accessPolicy 工作区访问策略
     * @param syncService 同步 outbox 服务
     */
    @Autowired
    public WorkspaceTerminalService(
            PlatformProperties platformProperties,
            WorkspaceAuditService auditService,
            WorkspaceAccessPolicy accessPolicy,
            WorkspaceSyncService syncService) {
        this.platformProperties = platformProperties;
        this.auditService = auditService;
        this.accessPolicy = accessPolicy;
        this.syncService = syncService;
    }

    @Transactional
    public TerminalExecResponse exec(AuthenticatedUser actor, UUID workspaceId, TerminalExecRequest request) {
        WorkspaceConfiguration workspace = actor == null
                ? accessPolicy.requireActiveWorkspace(workspaceId)
                : accessPolicy.requireActiveWorkspace(actor, workspaceId);
        Path root = workspaceRoot(workspace);
        String cwd = normalizeVirtual(request.cwd());
        List<String> tokens = tokenize(request.command());
        if (tokens.isEmpty()) {
            return new TerminalExecResponse("", cwd, 0, false);
        }
        String name = tokens.getFirst();
        List<String> args = tokens.subList(1, tokens.size());

        CommandResult result = switch (name) {
            case "help" -> new CommandResult(HELP, cwd, 0);
            case "pwd" -> new CommandResult(cwd + "\n", cwd, 0);
            case "cd" -> changeDirectory(root, cwd, args);
            case "ls" -> list(root, cwd, args);
            case "cat" -> cat(root, cwd, args, ReadMode.ALL, 0);
            case "head" -> cat(root, cwd, args, ReadMode.HEAD, 10);
            case "tail" -> cat(root, cwd, args, ReadMode.TAIL, 10);
            case "tree" -> tree(root, cwd, args);
            case "du" -> du(root, cwd, args);
            case "find" -> find(root, cwd, args);
            case "upload" -> new CommandResult(DIM + "请使用面板「⬆ 上传文件」按钮或拖拽文件到终端区域。" + RESET + "\n", cwd, 0);
            default -> new CommandResult(
                    RED + "✗ 命令不在白名单内：" + name + RESET + "\n" + DIM + "输入 help 查看可用命令。" + RESET + "\n",
                    cwd, 127);
        };

        boolean truncated = result.output().length() > MAX_OUTPUT_CHARS;
        String output = truncated ? result.output().substring(0, MAX_OUTPUT_CHARS) : result.output();
        auditService.record(actor, "WORKSPACE_TERMINAL_EXEC", workspaceId,
                "command=" + name + ",cwd=" + cwd + ",exit=" + result.exitCode());
        return new TerminalExecResponse(output, result.cwd(), result.exitCode(), truncated);
    }

    @Transactional
    public TerminalUploadResponse upload(AuthenticatedUser actor, UUID workspaceId, String cwd, MultipartFile file) {
        WorkspaceConfiguration workspace = actor == null
                ? accessPolicy.requireActiveWorkspace(workspaceId)
                : accessPolicy.requireActiveWorkspace(actor, workspaceId);
        Path root = workspaceRoot(workspace);
        String base = normalizeVirtual(cwd == null || cwd.isBlank() ? "/references" : cwd);
        Path directory = resolvePhysical(root, base, null);
        if (!Files.isDirectory(directory)) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR);
        }
        String filename = sanitizeFilename(file.getOriginalFilename());
        if (file.getSize() > MAX_UPLOAD_BYTES) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR);
        }
        try {
            Path target = uniqueTarget(directory, filename);
            Path temp = Files.createTempFile(directory, ".upload-", ".tmp");
            file.transferTo(temp);
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            String virtualPath = toVirtual(root, target);
            enqueueFileChange(workspaceId, root, virtualPath);
            auditService.record(actor, "WORKSPACE_TERMINAL_UPLOAD", workspaceId,
                    "path=" + virtualPath + ",size=" + file.getSize());
            return new TerminalUploadResponse(virtualPath, file.getSize());
        } catch (IOException exception) {
            throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
        }
    }

    private void enqueueFileChange(UUID workspaceId, Path root, String virtualPath) {
        if (syncService != null) {
            syncService.enqueueFileChange(platformProperties.getPlatformId(), workspaceId, root,
                    virtualPath, com.nexumcraft.platform.workspace.domain.WorkspaceSyncOperation.UPSERT);
        }
    }

    // ---------------------------------------------------------------- 命令实现

    private CommandResult changeDirectory(Path root, String cwd, List<String> args) {
        String target = resolveVirtual(cwd, args.isEmpty() ? "/" : args.getFirst());
        Path physical = resolvePhysical(root, target, null);
        if (!Files.isDirectory(physical)) {
            return new CommandResult(RED + "✗ 目录不存在：" + target + RESET + "\n", cwd, 1);
        }
        return new CommandResult("", target, 0);
    }

    private CommandResult list(Path root, String cwd, List<String> args) {
        boolean longFormat = args.contains("-l");
        String pathArg = args.stream().filter(arg -> !arg.startsWith("-")).findFirst().orElse(null);
        String virtual = resolveVirtual(cwd, pathArg);
        Path target = resolvePhysical(root, virtual, null);
        if (Files.isRegularFile(target)) {
            return new CommandResult(formatName(target) + "\n", cwd, 0);
        }
        if (!Files.isDirectory(target)) {
            return new CommandResult(RED + "✗ 路径不存在：" + virtual + RESET + "\n", cwd, 1);
        }
        List<Path> entries;
        try (Stream<Path> stream = Files.list(target)) {
            entries = stream
                    .sorted(Comparator.comparing((Path p) -> !Files.isDirectory(p)).thenComparing(p -> p.getFileName().toString()))
                    .toList();
        } catch (IOException exception) {
            return ioError(virtual, cwd);
        }
        if (entries.isEmpty()) {
            return new CommandResult(DIM + "（空目录）" + RESET + "\n", cwd, 0);
        }
        StringBuilder output = new StringBuilder();
        if (longFormat) {
            DateTimeFormatter format = DateTimeFormatter.ofPattern("MM-dd HH:mm");
            for (Path entry : entries) {
                try {
                    boolean directory = Files.isDirectory(entry);
                    output.append(directory ? "d" : "-").append("  ");
                    output.append(String.format(Locale.ROOT, "%10s", directory ? "-" : humanSize(Files.size(entry)))).append("  ");
                    output.append(format.format(Files.getLastModifiedTime(entry).toInstant().atZone(java.time.ZoneId.systemDefault()))).append("  ");
                    output.append(formatName(entry)).append("\n");
                } catch (IOException exception) {
                    return ioError(virtual, cwd);
                }
            }
        } else {
            for (Path entry : entries) {
                output.append(formatName(entry)).append("  ");
            }
            output.append("\n");
        }
        return new CommandResult(output.toString(), cwd, 0);
    }

    private enum ReadMode { ALL, HEAD, TAIL }

    private CommandResult cat(Path root, String cwd, List<String> args, ReadMode mode, int defaultLines) {
        int lines = defaultLines;
        String pathArg = null;
        for (int i = 0; i < args.size(); i++) {
            String arg = args.get(i);
            if (arg.equals("-n") && i + 1 < args.size()) {
                try {
                    lines = Math.min(Math.max(Integer.parseInt(args.get(++i)), 1), 500);
                } catch (NumberFormatException exception) {
                    return new CommandResult(RED + "✗ 行数无效" + RESET + "\n", cwd, 1);
                }
            } else if (!arg.startsWith("-")) {
                pathArg = arg;
            }
        }
        if (pathArg == null) {
            return new CommandResult(RED + "✗ 缺少文件路径" + RESET + "\n", cwd, 1);
        }
        String virtual = resolveVirtual(cwd, pathArg);
        Path target = resolvePhysical(root, virtual, null);
        if (!Files.isRegularFile(target)) {
            return new CommandResult(RED + "✗ 文件不存在：" + virtual + RESET + "\n", cwd, 1);
        }
        try {
            if (Files.size(target) > MAX_READ_BYTES) {
                return new CommandResult(RED + "✗ 文件过大（>256KB），请用 head/tail 查看。" + RESET + "\n", cwd, 1);
            }
            byte[] bytes = Files.readAllBytes(target);
            for (byte b : bytes) {
                if (b == 0) {
                    return new CommandResult(RED + "✗ 二进制文件不支持在终端查看，可用 download 下载。" + RESET + "\n", cwd, 1);
                }
            }
            List<String> allLines = new String(bytes, StandardCharsets.UTF_8).lines().toList();
            List<String> selected = switch (mode) {
                case ALL -> allLines;
                case HEAD -> allLines.subList(0, Math.min(lines, allLines.size()));
                case TAIL -> allLines.subList(Math.max(allLines.size() - lines, 0), allLines.size());
            };
            return new CommandResult(String.join("\n", selected) + "\n", cwd, 0);
        } catch (IOException exception) {
            return ioError(virtual, cwd);
        }
    }

    private CommandResult tree(Path root, String cwd, List<String> args) {
        int depth = 3;
        String pathArg = null;
        for (int i = 0; i < args.size(); i++) {
            String arg = args.get(i);
            if (arg.equals("-L") && i + 1 < args.size()) {
                try {
                    depth = Math.min(Math.max(Integer.parseInt(args.get(++i)), 1), 5);
                } catch (NumberFormatException exception) {
                    return new CommandResult(RED + "✗ 深度无效" + RESET + "\n", cwd, 1);
                }
            } else if (!arg.startsWith("-")) {
                pathArg = arg;
            }
        }
        String virtual = resolveVirtual(cwd, pathArg);
        Path target = resolvePhysical(root, virtual, null);
        if (!Files.isDirectory(target)) {
            return new CommandResult(RED + "✗ 目录不存在：" + virtual + RESET + "\n", cwd, 1);
        }
        StringBuilder output = new StringBuilder(virtual).append("\n");
        int[] counter = {0};
        try {
            appendTree(target, "", depth, output, counter);
        } catch (IOException exception) {
            return ioError(virtual, cwd);
        }
        if (counter[0] >= MAX_TREE_ENTRIES) {
            output.append(DIM).append("… 已省略更多条目").append(RESET).append("\n");
        }
        return new CommandResult(output.toString(), cwd, 0);
    }

    private void appendTree(Path directory, String prefix, int depth, StringBuilder output, int[] counter) throws IOException {
        if (depth <= 0 || counter[0] >= MAX_TREE_ENTRIES) {
            return;
        }
        List<Path> entries;
        try (Stream<Path> stream = Files.list(directory)) {
            entries = stream
                    .sorted(Comparator.comparing((Path p) -> !Files.isDirectory(p)).thenComparing(p -> p.getFileName().toString()))
                    .limit(MAX_TREE_ENTRIES - counter[0])
                    .toList();
        }
        for (int i = 0; i < entries.size(); i++) {
            Path entry = entries.get(i);
            counter[0]++;
            boolean last = i == entries.size() - 1;
            output.append(prefix).append(last ? "└── " : "├── ").append(formatName(entry)).append("\n");
            if (Files.isDirectory(entry)) {
                appendTree(entry, prefix + (last ? "    " : "│   "), depth - 1, output, counter);
            }
        }
    }

    private CommandResult du(Path root, String cwd, List<String> args) {
        boolean summary = args.contains("-sh") || (args.contains("-s") && args.contains("-h")) || args.contains("-s");
        String pathArg = args.stream().filter(arg -> !arg.startsWith("-")).findFirst().orElse(null);
        String virtual = resolveVirtual(cwd, pathArg);
        Path target = resolvePhysical(root, virtual, null);
        if (!Files.exists(target)) {
            return new CommandResult(RED + "✗ 路径不存在：" + virtual + RESET + "\n", cwd, 1);
        }
        try {
            StringBuilder output = new StringBuilder();
            if (summary || !Files.isDirectory(target)) {
                output.append(String.format(Locale.ROOT, "%8s", humanSize(sizeOf(target)))).append("  ").append(virtual).append("\n");
            } else {
                try (Stream<Path> stream = Files.list(target)) {
                    for (Path entry : stream.sorted().toList()) {
                        output.append(String.format(Locale.ROOT, "%8s", humanSize(sizeOf(entry)))).append("  ")
                                .append(formatName(entry)).append("\n");
                    }
                }
            }
            return new CommandResult(output.toString(), cwd, 0);
        } catch (IOException exception) {
            return ioError(virtual, cwd);
        }
    }

    private long sizeOf(Path path) throws IOException {
        if (Files.isRegularFile(path)) {
            return Files.size(path);
        }
        long[] total = {0};
        int[] count = {0};
        try (Stream<Path> stream = Files.walk(path)) {
            for (Path entry : (Iterable<Path>) stream::iterator) {
                if (++count[0] > MAX_WALK_FILES) break;
                if (Files.isRegularFile(entry)) total[0] += Files.size(entry);
            }
        }
        return total[0];
    }

    private CommandResult find(Path root, String cwd, List<String> args) {
        String pattern = null;
        String pathArg = null;
        for (int i = 0; i < args.size(); i++) {
            String arg = args.get(i);
            if (arg.equals("-name") && i + 1 < args.size()) {
                pattern = args.get(++i);
            } else if (!arg.startsWith("-")) {
                pathArg = arg;
            }
        }
        if (pattern == null) {
            return new CommandResult(RED + "✗ 仅支持 find [路径] -name <模式>" + RESET + "\n", cwd, 1);
        }
        String virtual = resolveVirtual(cwd, pathArg);
        Path target = resolvePhysical(root, virtual, null);
        if (!Files.exists(target)) {
            return new CommandResult(RED + "✗ 路径不存在：" + virtual + RESET + "\n", cwd, 1);
        }
        var matcher = target.getFileSystem().getPathMatcher("glob:" + pattern);
        StringBuilder output = new StringBuilder();
        int[] count = {0};
        try (Stream<Path> stream = Files.walk(target)) {
            for (Path entry : (Iterable<Path>) stream::iterator) {
                if (count[0] >= MAX_FIND_RESULTS) break;
                if (matcher.matches(entry.getFileName())) {
                    output.append(toVirtual(root, entry)).append("\n");
                    count[0]++;
                }
            }
        } catch (IOException exception) {
            return ioError(virtual, cwd);
        }
        if (count[0] == 0) {
            output.append(DIM).append("（无匹配结果）").append(RESET).append("\n");
        } else if (count[0] >= MAX_FIND_RESULTS) {
            output.append(DIM).append("… 已省略更多结果").append(RESET).append("\n");
        }
        return new CommandResult(output.toString(), cwd, 0);
    }

    // ---------------------------------------------------------------- 沙箱与工具

    /** 虚拟路径归一化：始终返回以 / 开头的虚拟路径，越界段在根部被截断。 */
    private String normalizeVirtual(String cwd) {
        return resolveVirtual("/", cwd);
    }

    /** 将 arg（绝对或相对）基于 cwd 归一化为虚拟路径；.. 在根部被截断，无法逃逸。 */
    private String resolveVirtual(String cwd, String arg) {
        Deque<String> segments = new ArrayDeque<>();
        if (arg == null || arg.isBlank() || !arg.startsWith("/")) {
            pushSegments(segments, cwd);
        }
        if (arg != null && !arg.isBlank()) {
            pushSegments(segments, arg);
        }
        return segments.isEmpty() ? "/" : "/" + String.join("/", segments);
    }

    private void pushSegments(Deque<String> segments, String path) {
        if (path == null) return;
        for (String segment : path.split("/")) {
            if (segment.isEmpty() || segment.equals(".")) continue;
            if (segment.equals("..")) {
                segments.pollLast();
            } else if (!segment.chars().anyMatch(Character::isISOControl)) {
                segments.addLast(segment);
            }
        }
    }

    /** 虚拟路径 → 物理路径：normalize + startsWith + realpath 双重校验。 */
    private Path resolvePhysical(Path root, String virtual, String ignored) {
        String relative = virtual.startsWith("/") ? virtual.substring(1) : virtual;
        Path target = relative.isEmpty() ? root : root.resolve(relative).normalize();
        if (!target.startsWith(root)) {
            throw new WorkspaceException(ApiErrorCode.PATH_OUT_OF_BOUND);
        }
        if (Files.exists(target)) {
            try {
                if (!target.toRealPath().startsWith(root.toRealPath())) {
                    throw new WorkspaceException(ApiErrorCode.PATH_OUT_OF_BOUND);
                }
            } catch (IOException exception) {
                throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
            }
        }
        return target;
    }

    private String toVirtual(Path root, Path physical) {
        String relative = root.relativize(physical).toString().replace(java.io.File.separatorChar, '/');
        return relative.isEmpty() ? "/" : "/" + relative;
    }

    private Path workspaceRoot(WorkspaceConfiguration workspace) {
        Path root = Path.of(workspace.getPath()).toAbsolutePath().normalize();
        Path platformRoot = new PlatformRootService(platformProperties.getRootDirectory()).ensureUsable();
        if (!root.startsWith(platformRoot) || !Files.isDirectory(root)) {
            throw new WorkspaceException(ApiErrorCode.NOT_FOUND);
        }
        return root;
    }

    private List<String> tokenize(String command) {
        List<String> tokens = new ArrayList<>();
        if (command == null) return tokens;
        StringBuilder current = new StringBuilder();
        char quote = 0;
        for (char c : command.trim().toCharArray()) {
            if (quote != 0) {
                if (c == quote) quote = 0;
                else current.append(c);
            } else if (c == '"' || c == '\'') {
                quote = c;
            } else if (Character.isWhitespace(c)) {
                if (!current.isEmpty()) {
                    tokens.add(current.toString());
                    current.setLength(0);
                }
            } else if (!Character.isISOControl(c)) {
                current.append(c);
            }
        }
        if (!current.isEmpty()) tokens.add(current.toString());
        return tokens.stream().filter(token -> token.length() <= 256).toList();
    }

    private String sanitizeFilename(String original) {
        String name = original == null ? "" : Path.of(original.replace('\\', '/')).getFileName().toString().trim();
        if (name.isEmpty() || name.chars().anyMatch(Character::isISOControl)) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR);
        }
        return name.length() > 128 ? name.substring(name.length() - 128) : name;
    }

    private Path uniqueTarget(Path directory, String filename) {
        Path candidate = directory.resolve(filename).normalize();
        if (!Files.exists(candidate)) return candidate;
        int dot = filename.lastIndexOf('.');
        String base = dot > 0 ? filename.substring(0, dot) : filename;
        String ext = dot > 0 ? filename.substring(dot) : "";
        for (int i = 2; i < 100; i++) {
            Path next = directory.resolve(base + " (" + i + ")" + ext).normalize();
            if (!Files.exists(next)) return next;
        }
        throw new WorkspaceException(ApiErrorCode.CONFLICT);
    }

    private String formatName(Path entry) {
        String name = entry.getFileName().toString();
        return Files.isDirectory(entry) ? BLUE + name + "/" + RESET : name;
    }

    private String humanSize(long bytes) {
        if (bytes < 1024) return bytes + "B";
        if (bytes < 1024 * 1024) return String.format(Locale.ROOT, "%.1fK", bytes / 1024.0);
        if (bytes < 1024L * 1024 * 1024) return String.format(Locale.ROOT, "%.1fM", bytes / (1024.0 * 1024));
        return String.format(Locale.ROOT, "%.1fG", bytes / (1024.0 * 1024 * 1024));
    }

    private CommandResult ioError(String virtual, String cwd) {
        return new CommandResult(RED + "✗ 读取失败：" + virtual + RESET + "\n", cwd, 1);
    }

    private record CommandResult(String output, String cwd, int exitCode) {
    }
}
