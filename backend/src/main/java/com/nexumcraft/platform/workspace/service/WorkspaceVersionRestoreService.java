package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersion;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionFile;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionKind;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncOperation;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionFileRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionRepository;
import com.nexumcraft.platform.workspace.web.WorkspaceVersionCreateRequest;
import com.nexumcraft.platform.workspace.web.WorkspaceVersionRestoreRequest;
import com.nexumcraft.platform.workspace.web.WorkspaceVersionRestoreResponse;
import com.nexumcraft.platform.workspace.web.WorkspaceVersionSummaryResponse;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.HexFormat;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 将 baseline/manual 版本安全恢复到当前工作副本。 */
@Service
public class WorkspaceVersionRestoreService {
    private static final List<WorkspaceVersionKind> USER_VISIBLE_KINDS = List.of(
            WorkspaceVersionKind.BASELINE, WorkspaceVersionKind.MANUAL);

    private final PlatformProperties platformProperties;
    private final WorkspaceAccessPolicy accessPolicy;
    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceVersionRepository versionRepository;
    private final WorkspaceVersionFileRepository fileRepository;
    private final WorkspaceManifestBuilder manifestBuilder;
    private final WorkspaceVersionLifecycleService lifecycleService;
    private final WorkspaceSyncService syncService;
    private final WorkspaceBlobStore blobStore;
    private final WorkspaceDirectoryCatalog directoryCatalog = new WorkspaceDirectoryCatalog();

    /** 创建工作区版本恢复服务。 */
    public WorkspaceVersionRestoreService(
            PlatformProperties platformProperties,
            WorkspaceAccessPolicy accessPolicy,
            WorkspaceRepository workspaceRepository,
            WorkspaceVersionRepository versionRepository,
            WorkspaceVersionFileRepository fileRepository,
            WorkspaceManifestBuilder manifestBuilder,
            WorkspaceVersionLifecycleService lifecycleService,
            WorkspaceSyncService syncService,
            WorkspaceBlobStore blobStore) {
        this.platformProperties = platformProperties;
        this.accessPolicy = accessPolicy;
        this.workspaceRepository = workspaceRepository;
        this.versionRepository = versionRepository;
        this.fileRepository = fileRepository;
        this.manifestBuilder = manifestBuilder;
        this.lifecycleService = lifecycleService;
        this.syncService = syncService;
        this.blobStore = blobStore;
    }

    /**
     * 原子恢复目标版本，并为恢复后的工作副本安排异步持久化。
     *
     * @param actor 当前操作者
     * @param workspaceId 工作区标识
     * @param versionId 目标版本标识
     * @param request 恢复安全选项
     * @return 恢复结果
     */
    @Transactional
    public WorkspaceVersionRestoreResponse restore(
            AuthenticatedUser actor,
            UUID workspaceId,
            UUID versionId,
            WorkspaceVersionRestoreRequest request) {
        WorkspaceConfiguration workspace = actor == null
                ? accessPolicy.requireActiveWorkspace(workspaceId)
                : accessPolicy.requireActiveWorkspace(actor, workspaceId);
        lockWorkspace(workspaceId);
        WorkspaceVersion target = findVisibleVersion(workspaceId, versionId);
        Path workspaceRoot = workspaceRoot(workspace);
        Path scopeRoot = scopeRoot(workspaceRoot, target.getScopeDir());
        WorkspaceManifestSnapshot current = manifestBuilder.build(scopeRoot);
        List<WorkspaceVersionFile> targetFiles = fileRepository
                .findByVersionIdOrderByPath(target.getId());
        Map<String, FileState> currentFiles = currentFiles(current);
        Map<String, FileState> targetManifest = targetFiles(targetFiles);
        RestoreImpact impact = impact(currentFiles, targetManifest);

        UUID snapshotVersionId = null;
        if (request != null && request.snapshotCurrentOrDefault() && hasUnsavedChanges(
                workspaceId, target.getScopeDir(), current)) {
            WorkspaceVersionSummaryResponse snapshot = lifecycleService.create(
                    actor, workspaceId,
                    new WorkspaceVersionCreateRequest(target.getScopeDir(), "恢复前自动保存"));
            snapshotVersionId = snapshot.id();
        }

        Swap swap = prepareAndInstall(workspaceRoot, scopeRoot, targetFiles);
        int queuedChanges;
        try {
            queuedChanges = enqueueChanges(
                    workspaceId, workspaceRoot, target.getScopeDir(), currentFiles, targetManifest);
        } catch (RuntimeException exception) {
            rollback(swap);
            throw exception;
        }
        cleanup(swap.backup(), swap.tempRoot());
        return new WorkspaceVersionRestoreResponse(
                target.getId(), target.getScopeDir(), snapshotVersionId,
                impact.fileCount(), impact.bytes(), queuedChanges, queuedChanges > 0, Instant.now());
    }

    private boolean hasUnsavedChanges(UUID workspaceId, String scopeDir,
            WorkspaceManifestSnapshot current) {
        List<WorkspaceVersion> versions = versionRepository
                .findByPlatformIdAndWorkspaceIdAndScopeDirAndKindInOrderByVersionNoDesc(
                        platformId(), workspaceId, scopeDir, USER_VISIBLE_KINDS);
        return versions.isEmpty() || !versions.get(0).getManifestHash().equals(current.manifestHash());
    }

    private WorkspaceVersion findVisibleVersion(UUID workspaceId, UUID versionId) {
        WorkspaceVersion version = versionRepository
                .findByPlatformIdAndWorkspaceIdAndId(platformId(), workspaceId, versionId)
                .orElseThrow(() -> new WorkspaceException(ApiErrorCode.NOT_FOUND));
        if (!USER_VISIBLE_KINDS.contains(version.getKind())) {
            throw new WorkspaceException(ApiErrorCode.NOT_FOUND);
        }
        return version;
    }

    private void lockWorkspace(UUID workspaceId) {
        workspaceRepository.findByPlatformIdAndIdForUpdate(platformId(), workspaceId)
                .orElseThrow(() -> new WorkspaceException(ApiErrorCode.NOT_FOUND));
    }

    private Path workspaceRoot(WorkspaceConfiguration workspace) {
        Path root = Path.of(workspace.getPath()).toAbsolutePath().normalize();
        Path platformRoot = new PlatformRootService(platformProperties.getRootDirectory())
                .ensureUsable();
        if (!root.startsWith(platformRoot)) {
            throw new WorkspaceException(ApiErrorCode.PATH_OUT_OF_BOUND);
        }
        try {
            Files.createDirectories(root);
        } catch (IOException exception) {
            throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
        }
        return root;
    }

    private Path scopeRoot(Path workspaceRoot, String scopeDir) {
        if (!directoryCatalog.isManagedScope(scopeDir)) {
            throw new WorkspaceException(ApiErrorCode.NOT_FOUND);
        }
        Path scopeRoot = workspaceRoot.resolve(scopeDir).normalize();
        if (!scopeRoot.startsWith(workspaceRoot)) {
            throw new WorkspaceException(ApiErrorCode.PATH_OUT_OF_BOUND);
        }
        return scopeRoot;
    }

    private Swap prepareAndInstall(Path workspaceRoot, Path scopeRoot,
            List<WorkspaceVersionFile> targetFiles) {
        Path tempRoot = null;
        try {
            tempRoot = Files.createTempDirectory(workspaceRoot, ".restore-");
            Path tempScope = tempRoot.resolve(scopeRoot.getFileName().toString());
            Files.createDirectories(tempScope);
            for (WorkspaceVersionFile file : targetFiles) {
                writeBlob(tempScope, file);
            }
            Path backup = workspaceRoot.resolve(".restore-backup-" + UUID.randomUUID()).normalize();
            boolean hadCurrent = Files.exists(scopeRoot);
            if (hadCurrent && !Files.isDirectory(scopeRoot)) {
                throw new WorkspaceBlobStorageException();
            }
            if (hadCurrent) {
                move(scopeRoot, backup);
            }
            try {
                move(tempScope, scopeRoot);
            } catch (RuntimeException exception) {
                if (hadCurrent && Files.exists(backup) && !Files.exists(scopeRoot)) {
                    move(backup, scopeRoot);
                }
                throw exception;
            }
            return new Swap(tempRoot, backup, scopeRoot, hadCurrent);
        } catch (IOException exception) {
            if (tempRoot != null) {
                deleteQuietly(tempRoot);
            }
            throw new WorkspaceBlobStorageException(exception);
        } catch (RuntimeException exception) {
            if (tempRoot != null) {
                deleteQuietly(tempRoot);
            }
            throw exception;
        }
    }

    private void writeBlob(Path tempScope, WorkspaceVersionFile file) {
        Path destination = tempScope.resolve(file.getPath()).normalize();
        if (!destination.startsWith(tempScope) || destination.equals(tempScope)) {
            throw new WorkspaceException(ApiErrorCode.PATH_OUT_OF_BOUND);
        }
        try {
            Files.createDirectories(destination.getParent());
            try (WorkspaceBlobDownload download = blobStore.open(platformId(), file.getBlobHash());
                    InputStream input = download.content();
                    OutputStream output = Files.newOutputStream(destination)) {
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                java.security.DigestOutputStream digestOutput =
                        new java.security.DigestOutputStream(output, digest);
                long copied = input.transferTo(digestOutput);
                digestOutput.flush();
                if (copied != file.getSizeBytes()
                        || !file.getBlobHash().equals(HexFormat.of().formatHex(digest.digest()))) {
                    throw new WorkspaceBlobStorageException();
                }
            }
        } catch (IOException exception) {
            throw new WorkspaceBlobStorageException(exception);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private int enqueueChanges(UUID workspaceId, Path workspaceRoot, String scopeDir,
            Map<String, FileState> currentFiles, Map<String, FileState> targetFiles) {
        Set<String> paths = new LinkedHashSet<>();
        paths.addAll(currentFiles.keySet());
        paths.addAll(targetFiles.keySet());
        int queued = 0;
        for (String path : paths) {
            FileState current = currentFiles.get(path);
            FileState target = targetFiles.get(path);
            if (target != null && target.equals(current)) {
                continue;
            }
            WorkspaceSyncOperation operation = target == null
                    ? WorkspaceSyncOperation.DELETE : WorkspaceSyncOperation.UPSERT;
            if (syncService.enqueueFileChange(platformId(), workspaceId, workspaceRoot,
                    scopeDir + "/" + path, operation).isPresent()) {
                queued++;
            }
        }
        return queued;
    }

    private Map<String, FileState> currentFiles(WorkspaceManifestSnapshot snapshot) {
        Map<String, FileState> result = new HashMap<>();
        snapshot.files().forEach(file -> result.put(file.path(), new FileState(file.hash(), file.sizeBytes())));
        return result;
    }

    private Map<String, FileState> targetFiles(List<WorkspaceVersionFile> files) {
        Map<String, FileState> result = new HashMap<>();
        files.forEach(file -> result.put(file.getPath(), new FileState(file.getBlobHash(), file.getSizeBytes())));
        return result;
    }

    private RestoreImpact impact(Map<String, FileState> current, Map<String, FileState> target) {
        Set<String> paths = new LinkedHashSet<>(current.keySet());
        paths.addAll(target.keySet());
        int count = 0;
        long bytes = 0L;
        for (String path : paths) {
            FileState currentFile = current.get(path);
            FileState targetFile = target.get(path);
            if (!targetFileEqualsCurrent(targetFile, currentFile)) {
                count++;
                if (currentFile != null) {
                    bytes += currentFile.sizeBytes();
                }
            }
        }
        return new RestoreImpact(count, bytes);
    }

    private boolean targetFileEqualsCurrent(FileState targetFile, FileState currentFile) {
        return targetFile != null && targetFile.equals(currentFile);
    }

    private void rollback(Swap swap) {
        try {
            if (Files.exists(swap.scopeRoot())) {
                deleteTree(swap.scopeRoot());
            }
            if (swap.hadCurrent() && Files.exists(swap.backup())) {
                move(swap.backup(), swap.scopeRoot());
            }
        } catch (RuntimeException exception) {
            throw new WorkspaceBlobStorageException(exception);
        }
    }

    private void cleanup(Path backup, Path tempRoot) {
        deleteQuietly(backup);
        deleteQuietly(tempRoot);
    }

    private void deleteQuietly(Path path) {
        try {
            if (Files.exists(path)) {
                deleteTree(path);
            }
        } catch (RuntimeException ignored) {
            // The restored scope is already installed; orphan cleanup can be retried separately.
        }
    }

    private void deleteTree(Path path) {
        try (var paths = Files.walk(path)) {
            paths.sorted(Comparator.reverseOrder()).forEach(item -> {
                try {
                    Files.deleteIfExists(item);
                } catch (IOException exception) {
                    throw new WorkspaceBlobStorageException(exception);
                }
            });
        } catch (IOException exception) {
            throw new WorkspaceBlobStorageException(exception);
        }
    }

    private void move(Path source, Path target) {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            try {
                Files.move(source, target);
            } catch (IOException moveException) {
                throw new WorkspaceBlobStorageException(moveException);
            }
        } catch (IOException exception) {
            throw new WorkspaceBlobStorageException(exception);
        }
    }

    private String platformId() {
        return platformProperties.getPlatformId();
    }

    private record FileState(String hash, long sizeBytes) {
    }

    private record RestoreImpact(int fileCount, long bytes) {
    }

    private record Swap(Path tempRoot, Path backup, Path scopeRoot, boolean hadCurrent) {
    }
}
