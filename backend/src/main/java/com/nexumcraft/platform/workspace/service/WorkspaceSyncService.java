package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.workspace.domain.WorkspaceSyncEntry;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncOperation;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncStatus;
import com.nexumcraft.platform.workspace.repository.WorkspaceSyncEntryRepository;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 将工作区文件变化转换为平台隔离的同步 outbox 条目。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
@Service
public class WorkspaceSyncService {
    private final WorkspaceSyncEntryRepository repository;
    private final WorkspaceDirectoryCatalog directoryCatalog;
    private final WorkspaceIgnoreRules ignoreRules;

    /**
     * 创建同步 outbox 服务。
     *
     * @param repository 同步条目仓储
     */
    public WorkspaceSyncService(WorkspaceSyncEntryRepository repository) {
        this.repository = repository;
        this.directoryCatalog = new WorkspaceDirectoryCatalog();
        this.ignoreRules = new WorkspaceIgnoreRules(directoryCatalog);
    }

    /**
     * 记录工作区文件变化；Git 及其他非版本目录返回空值。
     *
     * @param platformId 平台标识
     * @param workspaceId 工作区标识
     * @param workspaceRoot 工作区物理根
     * @param virtualPath 相对工作区根的虚拟路径
     * @param operation 变化类型
     * @return 保存的 outbox 条目，非受管目录返回空值
     */
    @Transactional
    public Optional<WorkspaceSyncEntry> enqueueFileChange(String platformId, UUID workspaceId,
            Path workspaceRoot, String virtualPath, WorkspaceSyncOperation operation) {
        Path normalizedRoot = requireRoot(workspaceRoot);
        Path target = resolveTarget(normalizedRoot, virtualPath);
        Optional<String> scope = managedScope(normalizedRoot, target);
        if (scope.isEmpty()) {
            return Optional.empty();
        }
        String path = relativePath(normalizedRoot, target);
        String hash = operation == WorkspaceSyncOperation.UPSERT
                ? hashFile(target) : null;
        return Optional.of(repository.save(WorkspaceSyncEntry.create(
                platformId, workspaceId, scope.orElseThrow(), operation, path, hash)));
    }

    /**
     * 判断 scope 是否存在尚未完成或已完成但尚未清理的同步条目。
     *
     * @param platformId 平台标识
     * @param workspaceId 工作区标识
     * @param scopeDir scope 目录
     * @param statuses 要阻塞对账的状态
     * @return 是否存在条目
     */
    @Transactional(readOnly = true)
    public boolean hasActiveEntries(String platformId, UUID workspaceId, String scopeDir,
            List<WorkspaceSyncStatus> statuses) {
        return repository.existsByPlatformIdAndWorkspaceIdAndScopeDirAndStatusIn(
                platformId, workspaceId, scopeDir, statuses);
    }

    private Path requireRoot(Path workspaceRoot) {
        if (workspaceRoot == null) {
            throw new IllegalArgumentException("workspace root is required");
        }
        return workspaceRoot.toAbsolutePath().normalize();
    }

    private Path resolveTarget(Path root, String virtualPath) {
        try {
            if (virtualPath == null || virtualPath.isBlank()) {
                throw new IllegalArgumentException("workspace path is required");
            }
            Path target = root.resolve(virtualPath).normalize();
            if (!target.startsWith(root)) {
                throw new IllegalArgumentException("workspace path is outside root");
            }
            return target;
        } catch (InvalidPathException exception) {
            throw new IllegalArgumentException("invalid workspace path", exception);
        }
    }

    private Optional<String> managedScope(Path root, Path target) {
        Path relative = root.relativize(target);
        if (relative.getNameCount() == 0) {
            return Optional.empty();
        }
        String relativePath = relative.toString()
                .replace(target.getFileSystem().getSeparator(), "/");
        if (!directoryCatalog.isManaged(relativePath)) {
            return Optional.empty();
        }
        String first = relative.getName(0).toString();
        if (WorkspaceDirectoryCatalog.GIT.equals(first)
                && ignoreRules.isExcluded(root.resolve(WorkspaceDirectoryCatalog.GIT), target)) {
            return Optional.empty();
        }
        return Optional.of(first);
    }

    private String relativePath(Path root, Path target) {
        Path relative = root.relativize(target);
        if (relative.getNameCount() < 2) {
            throw new IllegalArgumentException("workspace file path is required");
        }
        Path scopePath = relative.subpath(1, relative.getNameCount());
        String path = scopePath.toString().replace(target.getFileSystem().getSeparator(), "/");
        if (path.isBlank()) {
            throw new IllegalArgumentException("workspace file path is required");
        }
        return path;
    }

    private String hashFile(Path file) {
        if (!Files.isRegularFile(file)) {
            throw new IllegalArgumentException("workspace file is required");
        }
        try (InputStream input = Files.newInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) >= 0) {
                digest.update(buffer, 0, read);
            }
            return hex(digest.digest());
        } catch (IOException exception) {
            throw new WorkspaceBlobStorageException(exception);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private String hex(byte[] bytes) {
        StringBuilder result = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            result.append(String.format("%02x", value));
        }
        return result.toString();
    }
}
