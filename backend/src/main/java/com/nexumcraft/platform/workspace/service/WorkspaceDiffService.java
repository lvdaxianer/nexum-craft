package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersion;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionFile;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionKind;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionFileRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionRepository;
import com.nexumcraft.platform.workspace.web.WorkspaceDiffContentResponse;
import com.nexumcraft.platform.workspace.web.WorkspaceDiffFileResponse;
import com.nexumcraft.platform.workspace.web.WorkspaceDiffListResponse;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 为版本和当前工作副本提供受管目录内的文件级与文本级差异。 */
@Service
public class WorkspaceDiffService {
    private static final long MAX_TEXT_DIFF_BYTES = 2L * 1024 * 1024;
    private static final int SNIFF_BYTES = 8 * 1024;
    private static final long MAX_MYERS_TRACE_CELLS = 10_000_000L;
    private static final List<WorkspaceVersionKind> VISIBLE_KINDS = List.of(
            WorkspaceVersionKind.BASELINE, WorkspaceVersionKind.MANUAL);
    private static final Set<String> TEXT_EXTENSIONS = Set.of(
            "md", "markdown", "txt", "json", "yaml", "yml", "java", "ts", "tsx", "js",
            "jsx", "vue", "css", "scss", "less", "html", "htm", "xml", "sql", "py", "go",
            "rs", "c", "cc", "cpp", "h", "hh", "hpp", "sh", "bash", "zsh", "kts", "gradle",
            "properties", "toml", "ini", "conf", "graphql", "proto");

    private final PlatformProperties platformProperties;
    private final WorkspaceAccessPolicy accessPolicy;
    private final WorkspaceVersionRepository versionRepository;
    private final WorkspaceVersionFileRepository fileRepository;
    private final WorkspaceManifestBuilder manifestBuilder;
    private final WorkspaceBlobStore blobStore;
    private final WorkspaceVersionProperties properties;
    private final WorkspaceDirectoryCatalog directoryCatalog = new WorkspaceDirectoryCatalog();

    /**
     * 创建差异服务。
     *
     * @param platformProperties 平台配置
     * @param accessPolicy 工作区访问策略
     * @param versionRepository 版本仓储
     * @param fileRepository 版本文件仓储
     * @param manifestBuilder 实时 manifest 构建器
     * @param blobStore Blob 存储
     * @param properties 版本边界配置
     */
    public WorkspaceDiffService(
            PlatformProperties platformProperties,
            WorkspaceAccessPolicy accessPolicy,
            WorkspaceVersionRepository versionRepository,
            WorkspaceVersionFileRepository fileRepository,
            WorkspaceManifestBuilder manifestBuilder,
            WorkspaceBlobStore blobStore,
            WorkspaceVersionProperties properties) {
        this.platformProperties = platformProperties;
        this.accessPolicy = accessPolicy;
        this.versionRepository = versionRepository;
        this.fileRepository = fileRepository;
        this.manifestBuilder = manifestBuilder;
        this.blobStore = blobStore;
        this.properties = properties;
    }

    /** 查询分页文件差异。 */
    @Transactional(readOnly = true)
    public WorkspaceDiffListResponse list(
            UUID workspaceId, String scopeDir, String fromRef, String toRef, int page, int size) {
        validatePage(page, size);
        DiffContext context = context(workspaceId, scopeDir, fromRef, toRef);
        DiffSummaryPage summary = diffSummary(context.from(), context.to(), page, size);
        return new WorkspaceDiffListResponse(summary.items(), page, size,
                summary.totalElements(), summary.totalPages());
    }

    /** 按当前主体查询工作区差异。 */
    @Transactional(readOnly = true)
    public WorkspaceDiffListResponse list(
            AuthenticatedUser actor, UUID workspaceId, String scopeDir, String fromRef,
            String toRef, int page, int size) {
        accessPolicy.requireActiveWorkspace(actor, workspaceId);
        return list(workspaceId, scopeDir, fromRef, toRef, page, size);
    }

    /** 查询单文件内容差异。 */
    @Transactional(readOnly = true)
    public WorkspaceDiffContentResponse file(
            UUID workspaceId, String scopeDir, String fromRef, String toRef, String path) {
        DiffContext context = context(workspaceId, scopeDir, fromRef, toRef);
        String safePath = validatePath(path);
        FileState from = context.from().files().get(safePath);
        FileState to = context.to().files().get(safePath);
        if (from == null && to == null) {
            throw new WorkspaceException(ApiErrorCode.NOT_FOUND);
        }
        Analysis analysis = analyze(from, to, safePath);
        return new WorkspaceDiffContentResponse(safePath,
                analysis.fromContent(), analysis.toContent(), analysis.truncated(),
                analysis.binary(), size(from), size(to), analysis.addLines(), analysis.delLines());
    }

    /** 按当前主体查询单文件差异。 */
    @Transactional(readOnly = true)
    public WorkspaceDiffContentResponse file(
            AuthenticatedUser actor, UUID workspaceId, String scopeDir, String fromRef,
            String toRef, String path) {
        accessPolicy.requireActiveWorkspace(actor, workspaceId);
        return file(workspaceId, scopeDir, fromRef, toRef, path);
    }

    private DiffContext context(UUID workspaceId, String scopeDir, String fromRef, String toRef) {
        WorkspaceConfiguration workspace = accessPolicy.requireActiveWorkspace(workspaceId);
        String scope = validateScope(scopeDir);
        Side from = resolveSide(workspace, scope, fromRef);
        Side to = resolveSide(workspace, scope, toRef);
        return new DiffContext(from, to);
    }

    private Side resolveSide(WorkspaceConfiguration workspace, String scope, String ref) {
        if (ref == null || ref.isBlank()) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR,
                    Map.of("field", "versionRef"));
        }
        if ("current".equals(ref)) {
            Path scopeRoot = Path.of(workspace.getPath()).toAbsolutePath().normalize()
                    .resolve(scope).normalize();
            if (!scopeRoot.startsWith(Path.of(workspace.getPath()).toAbsolutePath().normalize())) {
                throw new WorkspaceException(ApiErrorCode.PATH_OUT_OF_BOUND);
            }
            return resolveCurrentSide(scopeRoot);
        }
        int versionNo = parseVersionNumber(ref);
        return resolveVersionSide(workspace, scope, versionNo);
    }

    /** 读取并校验当前工作副本侧的受控 manifest。 */
    private Side resolveCurrentSide(Path scopeRoot) {
        WorkspaceManifestSnapshot snapshot = buildCurrentSnapshot(scopeRoot);
        Map<String, FileState> files = new HashMap<>();
        for (WorkspaceManifestFile file : snapshot.files()) {
            Path path = scopeRoot.resolve(file.path()).normalize();
            if (!path.startsWith(scopeRoot) || !Files.isRegularFile(path)) {
                throw new WorkspaceException(ApiErrorCode.PATH_OUT_OF_BOUND);
            }
            files.put(file.path(), FileState.live(file.path(), file.hash(), file.sizeBytes(), path));
        }
        return new Side(files);
    }

    /** 读取并校验版本侧的受控 manifest。 */
    private Side resolveVersionSide(WorkspaceConfiguration workspace, String scope, int versionNo) {
        WorkspaceVersion version = versionRepository
                .findByPlatformIdAndWorkspaceIdAndScopeDirAndKindInOrderByVersionNoDesc(
                        platformId(), workspace.getId(), scope, VISIBLE_KINDS).stream()
                .filter(candidate -> candidate.getVersionNo() != null
                        && candidate.getVersionNo() == versionNo)
                .findFirst()
                .orElseThrow(() -> new WorkspaceException(ApiErrorCode.NOT_FOUND));
        Page<WorkspaceVersionFile> versionFiles = fileRepository.findByVersionId(version.getId(),
                PageRequest.of(0, properties.getMaxManifestFiles() + 1,
                        Sort.by(Sort.Direction.ASC, "path")));
        if (versionFiles.getTotalElements() > properties.getMaxManifestFiles()) {
            throw diffLimitExceeded();
        }
        Map<String, FileState> files = new HashMap<>();
        for (WorkspaceVersionFile file : versionFiles.getContent()) {
            String safePath = validatePath(file.getPath());
            files.put(safePath, FileState.blob(safePath, file.getBlobHash(), file.getSizeBytes()));
        }
        return new Side(files);
    }

    /**
     * 构建受上限保护的当前工作副本 manifest。
     *
     * @param scopeRoot scope 物理目录
     * @return 当前 manifest 快照
     */
    private WorkspaceManifestSnapshot buildCurrentSnapshot(Path scopeRoot) {
        try {
            return Files.isDirectory(scopeRoot)
                    ? manifestBuilder.build(scopeRoot)
                    : new WorkspaceManifestSnapshot(List.of(), "empty", 0L);
        } catch (IllegalArgumentException exception) {
            if ("workspace manifest file limit exceeded".equals(exception.getMessage())) {
                throw diffLimitExceeded();
            }
            throw exception;
        }
    }

    /**
     * 只组装当前页差异摘要，并返回完整计数。
     *
     * @param from 基准文件侧
     * @param to 目标文件侧
     * @param page 页码
     * @param size 页大小
     * @return 当前页摘要与总数
     */
    private DiffSummaryPage diffSummary(Side from, Side to, int page, int size) {
        validateDiffBoundary(from);
        validateDiffBoundary(to);
        long start = (long) page * size;
        List<WorkspaceDiffFileResponse> items = new ArrayList<>(size);
        long total = appendPageItems(from, to, unionPaths(from, to), start, size, items);
        int totalPages = total == 0L ? 0 : (int) ((total + size - 1) / size);
        return new DiffSummaryPage(List.copyOf(items), total, totalPages);
    }

    /** 合并两侧路径并保持稳定字典序。 */
    private Set<String> unionPaths(Side from, Side to) {
        Set<String> paths = new TreeSet<>(from.files().keySet());
        paths.addAll(to.files().keySet());
        return paths;
    }

    /** 遍历受控路径集合并只写入当前页摘要。 */
    private long appendPageItems(Side from, Side to, Set<String> paths,
            long start, int size, List<WorkspaceDiffFileResponse> items) {
        long total = 0L;
        for (String path : paths) {
            FileState oldFile = from.files().get(path);
            FileState newFile = to.files().get(path);
            if (same(oldFile, newFile)) {
                continue;
            }
            if (total >= start && items.size() < size) {
                items.add(summary(path, oldFile, newFile));
            }
            total++;
        }
        return total;
    }

    /** 将单个路径映射为不含正文的差异摘要。 */
    private WorkspaceDiffFileResponse summary(String path, FileState oldFile, FileState newFile) {
        String changeType = oldFile == null ? "added" : newFile == null ? "deleted" : "modified";
        return new WorkspaceDiffFileResponse(path, changeType, 0, 0,
                size(oldFile), size(newFile), false, false, true);
    }

    /** 校验单侧 manifest 是否超过统一安全边界。 */
    private void validateDiffBoundary(Side side) {
        if (side.files().size() > properties.getMaxManifestFiles()) {
            throw diffLimitExceeded();
        }
    }

    /** 创建不会泄露文件内容的差异超限错误。 */
    private WorkspaceException diffLimitExceeded() {
        return new WorkspaceException(ApiErrorCode.WORKSPACE_DIFF_LIMIT,
                Map.of("maxFiles", properties.getMaxManifestFiles()));
    }

    private Analysis analyze(FileState from, FileState to, String path) {
        Content oldContent = from == null ? Content.empty() : read(from);
        Content newContent = to == null ? Content.empty() : read(to);
        boolean truncated = oldContent.oversized() || newContent.oversized();
        boolean binary = oldContent.binary() || newContent.binary();
        if (binary || truncated) {
            return new Analysis(null, null, truncated, binary, 0, 0);
        }
        String oldText = from == null ? null : new String(oldContent.bytes(), StandardCharsets.UTF_8);
        String newText = to == null ? null : new String(newContent.bytes(), StandardCharsets.UTF_8);
        LineDelta delta = lineDelta(oldText, newText);
        return new Analysis(oldText, newText, false, false, delta.addLines(), delta.delLines());
    }

    private Content read(FileState file) {
        byte[] bytes;
        try {
            if (file.sizeBytes() > MAX_TEXT_DIFF_BYTES) {
                bytes = readAtMost(file, SNIFF_BYTES);
                return new Content(bytes, true, !isText(bytes, file.path()));
            }
            bytes = readAll(file);
        } catch (IOException exception) {
            throw new WorkspaceBlobStorageException(exception);
        }
        boolean oversized = bytes.length > MAX_TEXT_DIFF_BYTES;
        return new Content(bytes, oversized, !isText(bytes, file.path()));
    }

    private byte[] readAll(FileState file) throws IOException {
        if (file.livePath() != null) {
            return Files.readAllBytes(file.livePath());
        }
        try (WorkspaceBlobDownload download = blobStore.open(platformId(), file.hash())) {
            return download.content().readAllBytes();
        }
    }

    private byte[] readAtMost(FileState file, int maxBytes) throws IOException {
        if (file.livePath() != null) {
            try (InputStream input = Files.newInputStream(file.livePath())) {
                return input.readNBytes(maxBytes);
            }
        }
        try (WorkspaceBlobDownload download = blobStore.open(platformId(), file.hash())) {
            return download.content().readNBytes(maxBytes);
        }
    }

    private boolean isText(byte[] bytes, String path) {
        if (containsNul(bytes)) {
            return false;
        }
        String value;
        try {
            value = decodeUtf8(bytes);
        } catch (CharacterCodingException exception) {
            return false;
        }
        String extension = extension(path);
        if (TEXT_EXTENSIONS.contains(extension)) {
            return true;
        }
        return value.chars().allMatch(character -> character == '\n' || character == '\r'
                || character == '\t' || character == '\f' || character >= 0x20);
    }

    private String decodeUtf8(byte[] bytes) throws CharacterCodingException {
        CharBuffer decoded = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes));
        return decoded.toString();
    }

    private LineDelta lineDelta(String from, String to) {
        List<String> oldLines = lines(from);
        List<String> newLines = lines(to);
        if (oldLines.equals(newLines)) {
            return new LineDelta(0, 0);
        }
        long max = Math.max(oldLines.size(), newLines.size());
        long vectorLength = max * 2L + 1L;
        if (vectorLength * vectorLength > MAX_MYERS_TRACE_CELLS) {
            return new LineDelta(newLines.size(), oldLines.size());
        }
        List<int[]> trace = new ArrayList<>();
        int offset = oldLines.size() + newLines.size();
        int[] vector = new int[offset * 2 + 1];
        Arrays.fill(vector, 0);
        int endDistance = 0;
        outer:
        for (int distance = 0; distance <= oldLines.size() + newLines.size(); distance++) {
            int[] current = vector.clone();
            trace.add(current);
            for (int diagonal = -distance; diagonal <= distance; diagonal += 2) {
                int index = offset + diagonal;
                int x;
                if (diagonal == -distance
                        || diagonal != distance && vector[index - 1] < vector[index + 1]) {
                    x = vector[index + 1];
                } else {
                    x = vector[index - 1] + 1;
                }
                int y = x - diagonal;
                while (x < oldLines.size() && y < newLines.size()
                        && oldLines.get(x).equals(newLines.get(y))) {
                    x++;
                    y++;
                }
                current[index] = x;
                if (x >= oldLines.size() && y >= newLines.size()) {
                    vector = current;
                    endDistance = distance;
                    break outer;
                }
            }
            vector = current;
        }
        int additions = 0;
        int deletions = 0;
        int x = oldLines.size();
        int y = newLines.size();
        for (int distance = endDistance; distance > 0; distance--) {
            int[] previous = trace.get(distance - 1);
            int diagonal = x - y;
            int previousDiagonal;
            if (diagonal == -distance
                    || diagonal != distance
                    && previous[offset + diagonal - 1] < previous[offset + diagonal + 1]) {
                previousDiagonal = diagonal + 1;
            } else {
                previousDiagonal = diagonal - 1;
            }
            int previousX = previous[offset + previousDiagonal];
            int previousY = previousX - previousDiagonal;
            while (x > previousX && y > previousY) {
                x--;
                y--;
            }
            if (x == previousX) {
                additions++;
                y--;
            } else {
                deletions++;
                x--;
            }
        }
        return new LineDelta(additions, deletions);
    }

    private List<String> lines(String value) {
        if (value == null || value.isEmpty()) {
            return List.of();
        }
        String normalized = value.replace("\r\n", "\n").replace('\r', '\n');
        String[] split = normalized.split("\n", -1);
        int length = split.length > 0 && split[split.length - 1].isEmpty()
                ? split.length - 1 : split.length;
        return List.of(Arrays.copyOf(split, length));
    }

    private boolean same(FileState from, FileState to) {
        return from != null && to != null && from.hash().equals(to.hash())
                && from.sizeBytes() == to.sizeBytes();
    }

    private long size(FileState file) {
        return file == null ? 0L : file.sizeBytes();
    }

    private String validateScope(String scopeDir) {
        if (!directoryCatalog.isManagedScope(scopeDir)) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR,
                    Map.of("field", "scopeDir"));
        }
        return scopeDir;
    }

    private String validatePath(String path) {
        if (path == null || path.isBlank() || path.indexOf('\0') >= 0
                || path.startsWith("/") || path.contains("\\")) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR,
                    Map.of("field", "path"));
        }
        String[] segments = path.split("/", -1);
        for (String segment : segments) {
            if (segment.isBlank() || ".".equals(segment) || "..".equals(segment)) {
                throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR,
                        Map.of("field", "path"));
            }
        }
        return path;
    }

    private int parseVersionNumber(String ref) {
        if (!ref.matches("v[1-9][0-9]*")) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR,
                    Map.of("field", "versionRef"));
        }
        try {
            return Math.toIntExact(Long.parseLong(ref.substring(1)));
        } catch (NumberFormatException | ArithmeticException exception) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR,
                    Map.of("field", "versionRef"));
        }
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 200) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR,
                    Map.of("field", "page/size"));
        }
    }

    private String extension(String path) {
        int separator = path.lastIndexOf('/');
        int dot = path.lastIndexOf('.');
        return dot > separator && dot + 1 < path.length()
                ? path.substring(dot + 1).toLowerCase(java.util.Locale.ROOT) : "";
    }

    private boolean containsNul(byte[] bytes) {
        for (byte value : bytes) {
            if (value == 0) {
                return true;
            }
        }
        return false;
    }

    private String platformId() {
        return platformProperties.getPlatformId();
    }

    private record DiffContext(Side from, Side to) { }

    private record DiffSummaryPage(
            List<WorkspaceDiffFileResponse> items, long totalElements, int totalPages) { }

    private record Side(Map<String, FileState> files) { }

    private record FileState(String path, String hash, long sizeBytes, Path livePath) {
        private static FileState live(String path, String hash, long sizeBytes, Path livePath) {
            return new FileState(path, hash, sizeBytes, livePath);
        }

        private static FileState blob(String path, String hash, long sizeBytes) {
            return new FileState(path, hash, sizeBytes, null);
        }
    }

    private record Content(byte[] bytes, boolean oversized, boolean binary) {
        private static Content empty() {
            return new Content(new byte[0], false, false);
        }
    }

    private record Analysis(
            String fromContent, String toContent, boolean truncated, boolean binary,
            int addLines, int delLines) { }

    private record LineDelta(int addLines, int delLines) { }
}
