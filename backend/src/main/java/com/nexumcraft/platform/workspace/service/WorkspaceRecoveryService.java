package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceStatus;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersion;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionFile;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionKind;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionFileRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionRepository;
import com.nexumcraft.platform.workspace.web.WorkspaceRecoveryResponse;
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
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 从最近 checkpoint 原子重建缺失或空的工作区目录。 */
@Service
public class WorkspaceRecoveryService {
    private final WorkspaceDirectoryCatalog directoryCatalog = new WorkspaceDirectoryCatalog();

    private final PlatformProperties platformProperties;
    private final WorkspaceAccessPolicy accessPolicy;
    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceVersionRepository versionRepository;
    private final WorkspaceVersionFileRepository fileRepository;
    private final WorkspaceBlobStore blobStore;

    /** 创建工作区灾备恢复服务。 */
    public WorkspaceRecoveryService(
            PlatformProperties platformProperties,
            WorkspaceAccessPolicy accessPolicy,
            WorkspaceRepository workspaceRepository,
            WorkspaceVersionRepository versionRepository,
            WorkspaceVersionFileRepository fileRepository,
            WorkspaceBlobStore blobStore) {
        this.platformProperties = platformProperties;
        this.accessPolicy = accessPolicy;
        this.workspaceRepository = workspaceRepository;
        this.versionRepository = versionRepository;
        this.fileRepository = fileRepository;
        this.blobStore = blobStore;
    }

    /** 恢复缺失或空的工作区；已有内容时保持幂等并直接返回。 */
    @Transactional(noRollbackFor = WorkspaceRecoveryFailedException.class)
    public WorkspaceRecoveryResponse recover(AuthenticatedUser actor, UUID workspaceId) {
        WorkspaceConfiguration workspace = actor == null
                ? accessPolicy.requireActiveWorkspace(workspaceId)
                : accessPolicy.requireActiveWorkspace(actor, workspaceId);
        lockWorkspace(workspaceId);
        Path workspaceRoot = workspaceRoot(workspace);
        if (hasContent(workspaceRoot)) {
            return response(workspace, "not_required", 0, 0, 0L, false);
        }

        workspace.updateStatus(WorkspaceStatus.RECOVERING);
        workspaceRepository.saveAndFlush(workspace);
        try {
            RecoveryPlan plan = loadPlan(workspaceId);
            RecoveryInstall install = prepareAndInstall(workspaceRoot, plan);
            cleanup(install.backup(), install.staging());
            workspace.updateStatus(WorkspaceStatus.READY);
            workspaceRepository.saveAndFlush(workspace);
            return response(workspace, "recovered", plan.scopeCount(), plan.fileCount(),
                    plan.totalBytes(), false);
        } catch (WorkspaceRecoveryFailedException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            workspace.updateStatus(WorkspaceStatus.RECOVERING);
            workspaceRepository.saveAndFlush(workspace);
            throw new WorkspaceRecoveryFailedException();
        }
    }

    private RecoveryPlan loadPlan(UUID workspaceId) {
        List<ScopePlan> scopes = directoryCatalog.managedScopeNames().stream()
                .map(scope -> loadScope(workspaceId, scope))
                .toList();
        int fileCount = scopes.stream().mapToInt(scope -> scope.files().size()).sum();
        long totalBytes = scopes.stream().flatMap(scope -> scope.files().stream())
                .mapToLong(WorkspaceVersionFile::getSizeBytes).sum();
        return new RecoveryPlan(scopes, fileCount, totalBytes);
    }

    private ScopePlan loadScope(UUID workspaceId, String scopeDir) {
        List<WorkspaceVersion> checkpoints = versionRepository
                .findByPlatformIdAndWorkspaceIdAndScopeDirAndKindOrderByCreatedAtDesc(
                        platformId(), workspaceId, scopeDir, WorkspaceVersionKind.CHECKPOINT);
        if (checkpoints.isEmpty()) {
            return new ScopePlan(scopeDir, List.of());
        }
        WorkspaceVersion checkpoint = checkpoints.getFirst();
        return new ScopePlan(scopeDir, fileRepository.findByVersionIdOrderByPath(checkpoint.getId()));
    }

    private RecoveryInstall prepareAndInstall(Path workspaceRoot, RecoveryPlan plan) {
        Path staging = null;
        Path backup = workspaceRoot.resolveSibling(".recovery-backup-" + UUID.randomUUID());
        boolean hadWorkspace = Files.exists(workspaceRoot);
        try {
            Path parent = workspaceRoot.getParent();
            if (parent == null) {
                throw new WorkspaceRecoveryFailedException();
            }
            Files.createDirectories(parent);
            staging = Files.createTempDirectory(parent, ".recovery-");
            for (ScopePlan scope : plan.scopes()) {
                Path scopeRoot = staging.resolve(scope.scopeDir());
                Files.createDirectories(scopeRoot);
                for (WorkspaceVersionFile file : scope.files()) {
                    writeBlob(scopeRoot, file);
                }
            }
            if (hadWorkspace) {
                if (!Files.isDirectory(workspaceRoot) || Files.isSymbolicLink(workspaceRoot)) {
                    throw new WorkspaceRecoveryFailedException();
                }
                move(workspaceRoot, backup);
            }
            try {
                move(staging, workspaceRoot);
            } catch (RuntimeException exception) {
                if (hadWorkspace && Files.exists(backup) && !Files.exists(workspaceRoot)) {
                    move(backup, workspaceRoot);
                }
                throw exception;
            }
            return new RecoveryInstall(staging, backup, hadWorkspace);
        } catch (WorkspaceRecoveryFailedException exception) {
            deleteQuietly(staging);
            throw exception;
        } catch (IOException | RuntimeException exception) {
            deleteQuietly(staging);
            if (hadWorkspace && Files.exists(backup) && !Files.exists(workspaceRoot)) {
                move(backup, workspaceRoot);
            }
            throw new WorkspaceRecoveryFailedException();
        }
    }

    private void writeBlob(Path scopeRoot, WorkspaceVersionFile file) {
        validateManifestPath(file.getPath());
        Path destination = scopeRoot.resolve(file.getPath()).normalize();
        if (!destination.startsWith(scopeRoot) || destination.equals(scopeRoot)
                || file.getPath().isBlank()) {
            throw new WorkspaceRecoveryFailedException();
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
                String actualHash = HexFormat.of().formatHex(digest.digest());
                if (copied != file.getSizeBytes() || !actualHash.equals(file.getBlobHash())) {
                    throw new WorkspaceRecoveryFailedException();
                }
            }
        } catch (WorkspaceRecoveryFailedException exception) {
            throw exception;
        } catch (IOException exception) {
            throw new WorkspaceRecoveryFailedException();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private void validateManifestPath(String path) {
        if (path == null || path.isBlank() || path.startsWith("/") || path.contains("\\")) {
            throw new WorkspaceRecoveryFailedException();
        }
        for (String segment : path.split("/", -1)) {
            if (segment.isBlank() || ".".equals(segment) || "..".equals(segment)) {
                throw new WorkspaceRecoveryFailedException();
            }
        }
    }

    private boolean hasContent(Path workspaceRoot) {
        if (!Files.exists(workspaceRoot)) {
            return false;
        }
        if (!Files.isDirectory(workspaceRoot) || Files.isSymbolicLink(workspaceRoot)) {
            throw new WorkspaceException(ApiErrorCode.PATH_OUT_OF_BOUND);
        }
        try (var entries = Files.walk(workspaceRoot)) {
            return entries.filter(path -> !path.equals(workspaceRoot))
                    .anyMatch(Files::isRegularFile);
        } catch (IOException exception) {
            throw new WorkspaceRecoveryFailedException();
        }
    }

    private Path workspaceRoot(WorkspaceConfiguration workspace) {
        Path root = Path.of(workspace.getPath()).toAbsolutePath().normalize();
        Path platformRoot = new PlatformRootService(platformProperties.getRootDirectory())
                .ensureUsable();
        if (!root.startsWith(platformRoot) || root.equals(platformRoot)) {
            throw new WorkspaceException(ApiErrorCode.PATH_OUT_OF_BOUND);
        }
        return root;
    }

    private void lockWorkspace(UUID workspaceId) {
        workspaceRepository.findByPlatformIdAndIdForUpdate(platformId(), workspaceId)
                .orElseThrow(() -> new WorkspaceException(ApiErrorCode.NOT_FOUND));
    }

    private WorkspaceRecoveryResponse response(
            WorkspaceConfiguration workspace, String status, int scopes, int files,
            long bytes, boolean retryable) {
        return new WorkspaceRecoveryResponse(workspace.getId(), status, workspace.getStatus(),
                scopes, files, bytes, retryable, Instant.now());
    }

    private void cleanup(Path backup, Path staging) {
        deleteQuietly(backup);
        deleteQuietly(staging);
    }

    private void deleteQuietly(Path path) {
        if (path == null) {
            return;
        }
        try {
            if (Files.exists(path)) {
                try (var paths = Files.walk(path)) {
                    paths.sorted(Comparator.reverseOrder()).forEach(item -> {
                        try {
                            Files.deleteIfExists(item);
                        } catch (IOException ignored) {
                            // 下次恢复前继续尝试清理临时目录。
                        }
                    });
                }
            }
        } catch (IOException ignored) {
            // 恢复点已经切换成功，临时目录不影响工作区可用性。
        }
    }

    private void move(Path source, Path target) {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            try {
                Files.move(source, target);
            } catch (IOException moveException) {
                throw new WorkspaceRecoveryFailedException();
            }
        } catch (IOException exception) {
            throw new WorkspaceRecoveryFailedException();
        }
    }

    private String platformId() {
        return platformProperties.getPlatformId();
    }

    private record ScopePlan(String scopeDir, List<WorkspaceVersionFile> files) { }

    private record RecoveryPlan(List<ScopePlan> scopes, int fileCount, long totalBytes) {
        private int scopeCount() {
            return (int) scopes.stream().filter(scope -> !scope.files().isEmpty()).count();
        }
    }

    private record RecoveryInstall(Path staging, Path backup, boolean hadWorkspace) { }
}
