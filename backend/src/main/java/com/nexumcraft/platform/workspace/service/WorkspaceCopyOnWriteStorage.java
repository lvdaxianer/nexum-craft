package com.nexumcraft.platform.workspace.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import com.nexumcraft.platform.workspace.domain.WorkspaceStorageMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 管理工作区的不可变内容基线和写时复制物化。
 *
 * <p>基线按受控目录内容哈希命名，同一平台根目录下相同内容只保留一份。工作区优先使用
 * 操作系统的 reflink 克隆；不支持时拒绝创建 Git 工作区，避免静默退化成大量完整复制。写入前
 * 通过临时文件替换目标，避免任何共享 inode 被原地覆盖。</p>
 */
@Service
public class WorkspaceCopyOnWriteStorage {
    private static final String BASELINES = "_platform/baselines";
    private static final long CLONE_TIMEOUT_SECONDS = 10;

    private final Path platformRoot;
    private final FileCloneStrategy fileCloneStrategy;

    @Autowired
    public WorkspaceCopyOnWriteStorage(com.nexumcraft.platform.common.config.PlatformProperties properties) {
        this(Path.of(properties.getRootDirectory()), new NativeFileCloneStrategy());
    }

    WorkspaceCopyOnWriteStorage(Path platformRoot, FileCloneStrategy fileCloneStrategy) {
        this.platformRoot = Objects.requireNonNull(platformRoot).toAbsolutePath().normalize();
        this.fileCloneStrategy = Objects.requireNonNull(fileCloneStrategy);
    }

    /** 将源工作区物化为共享基线，并为目标工作区创建独立文件视图。 */
    public Preparation cloneWorkspace(Path source, Path target, String baselineScope) {
        Path checkedSource = checkedPath(source);
        Path checkedTarget = checkedPath(target);
        if (!Files.isDirectory(checkedSource) || checkedSource.equals(checkedTarget)) {
            throw new WorkspaceStorageException("源工作区不可用");
        }
        String baselineKey = contentHash(checkedSource);
        Path baseline = baselinePath(baselineScope, baselineKey);
        boolean reused = Files.isDirectory(baseline);
        boolean baselineCreated = false;
        try {
            if (!reused) {
                Path staging = baseline.resolveSibling(baseline.getFileName() + ".pending-" + System.nanoTime());
                deleteTree(staging);
                copyTree(checkedSource, staging, false);
                Files.createDirectories(baseline.getParent());
                try {
                    Files.move(staging, baseline, StandardCopyOption.ATOMIC_MOVE);
                } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
                    Files.move(staging, baseline);
                }
                baselineCreated = true;
                makeReadOnly(baseline);
            }
            deleteTree(checkedTarget);
            Files.createDirectories(checkedTarget);
            WorkspaceStorageMode mode = copyTree(baseline, checkedTarget, true);
            makeWritable(checkedTarget);
            return new Preparation(baselineKey, baseline, mode, reused);
        } catch (IOException | RuntimeException exception) {
            deleteTree(checkedTarget);
            if (baselineCreated) deleteTree(baseline);
            throw exception instanceof WorkspaceStorageException storageException
                    ? storageException : new WorkspaceStorageException("工作区基线物化失败", exception);
        }
    }

    /** 将目标文件复制到独立 inode，供 Coding API 在覆盖前调用。 */
    public void prepareForWrite(Path target) {
        Path checked = checkedPath(target);
        if (!Files.isRegularFile(checked)) return;
        Path temporary = checked.resolveSibling(checked.getFileName() + ".cow-" + System.nanoTime());
        try {
            Files.copy(checked, temporary, StandardCopyOption.COPY_ATTRIBUTES);
            Files.move(temporary, checked, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
            try {
                Files.move(temporary, checked, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException moveException) {
                deleteTree(temporary);
                throw new WorkspaceStorageException("工作区文件写时复制失败", moveException);
            }
        } catch (IOException exception) {
            deleteTree(temporary);
            throw new WorkspaceStorageException("工作区文件写时复制失败", exception);
        }
    }

    /** 删除工作区引用；最后一个引用释放后再回收共享基线。 */
    public void releaseBaseline(Path baseline, boolean stillReferenced) {
        if (!stillReferenced && baseline != null) deleteTree(checkedPath(baseline));
    }

    public Path baselinePath(String baselineScope, String baselineKey) {
        return platformRoot.resolve(BASELINES).resolve(safe(baselineScope)).resolve(safe(baselineKey)).normalize();
    }

    private WorkspaceStorageMode copyTree(Path source, Path target, boolean preferClone) throws IOException {
        WorkspaceStorageMode mode = preferClone ? WorkspaceStorageMode.REFLINK : WorkspaceStorageMode.COPY_FALLBACK;
        try (Stream<Path> paths = Files.walk(source)) {
            for (Path path : paths.sorted().toList()) {
                Path destination = target.resolve(source.relativize(path)).normalize();
                if (Files.isSymbolicLink(path)) throw new WorkspaceStorageException("工作区不支持符号链接");
                if (Files.isDirectory(path)) {
                    Files.createDirectories(destination);
                } else {
                    Files.createDirectories(destination.getParent());
                    if (preferClone) {
                        WorkspaceStorageMode cloned = fileCloneStrategy.cloneFile(path, destination);
                        if (cloned != WorkspaceStorageMode.REFLINK) {
                            throw new WorkspaceStorageException("当前文件系统不支持安全的工作区 Copy-on-Write");
                        }
                    } else {
                        Files.copy(path, destination, StandardCopyOption.COPY_ATTRIBUTES);
                    }
                }
            }
        }
        return mode;
    }

    private String contentHash(Path source) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (Stream<Path> paths = Files.walk(source)) {
                for (Path path : paths.filter(Files::isRegularFile)
                        .sorted(Comparator.comparing(path -> source.relativize(path).toString())).toList()) {
                    digest.update(source.relativize(path).toString().replace('\\', '/').getBytes(StandardCharsets.UTF_8));
                    digest.update((byte) 0);
                    digest.update(Files.readAllBytes(path));
                    digest.update((byte) 0);
                }
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (IOException | NoSuchAlgorithmException exception) {
            throw new WorkspaceStorageException("无法计算工作区基线", exception);
        }
    }

    private Path checkedPath(Path path) {
        if (path == null) throw new WorkspaceStorageException("工作区路径不能为空");
        Path checked = path.toAbsolutePath().normalize();
        if (!checked.startsWith(platformRoot) || checked.equals(platformRoot)) {
            throw new WorkspaceStorageException("工作区路径越过平台根目录");
        }
        return checked;
    }

    private String safe(String value) {
        if (value == null || !value.matches("[A-Za-z0-9_-]+")) {
            throw new WorkspaceStorageException("无效的工作区基线标识");
        }
        return value;
    }

    private void makeReadOnly(Path directory) throws IOException {
        try (Stream<Path> paths = Files.walk(directory)) {
            paths.filter(Files::isRegularFile).forEach(path -> path.toFile().setWritable(false, false));
        }
    }

    private void makeWritable(Path directory) throws IOException {
        try (Stream<Path> paths = Files.walk(directory)) {
            paths.filter(Files::isRegularFile).forEach(path -> path.toFile().setWritable(true, false));
        }
    }

    private void deleteTree(Path path) {
        if (path == null || !Files.exists(path)) return;
        try (Stream<Path> paths = Files.walk(path)) {
            paths.sorted(Comparator.reverseOrder()).forEach(item -> {
                try {
                    item.toFile().setWritable(true, false);
                    Files.deleteIfExists(item);
                } catch (IOException exception) {
                    throw new WorkspaceStorageException("工作区存储清理失败", exception);
                }
            });
        } catch (IOException exception) {
            throw new WorkspaceStorageException("工作区存储清理失败", exception);
        }
    }

    record Preparation(String baselineKey, Path baseline, WorkspaceStorageMode mode, boolean reused) {
    }

    interface FileCloneStrategy {
        WorkspaceStorageMode cloneFile(Path source, Path target) throws IOException;
    }

    static final class NativeFileCloneStrategy implements FileCloneStrategy {
        @Override
        public WorkspaceStorageMode cloneFile(Path source, Path target) throws IOException {
            String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
            List<String> command = os.contains("mac")
                    ? List.of("cp", "-c", source.toString(), target.toString())
                    : os.contains("linux")
                    ? List.of("cp", "--reflink=always", source.toString(), target.toString())
                    : List.of();
            if (!command.isEmpty()) {
                try {
                    Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
                    if (process.waitFor(CLONE_TIMEOUT_SECONDS, TimeUnit.SECONDS) && process.exitValue() == 0) {
                        return WorkspaceStorageMode.REFLINK;
                    }
                    process.destroyForcibly();
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }
            }
            throw new WorkspaceStorageException("当前文件系统不支持安全的工作区 Copy-on-Write");
        }
    }
}
