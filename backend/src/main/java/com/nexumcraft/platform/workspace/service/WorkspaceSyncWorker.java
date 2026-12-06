package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.workspace.domain.WorkspaceBlobObject;
import com.nexumcraft.platform.workspace.domain.WorkspaceBlobObjectId;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncEntry;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncOperation;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncStatus;
import com.nexumcraft.platform.workspace.repository.WorkspaceBlobObjectRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceSyncEntryRepository;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 消费 workspace sync outbox，上传不可变 blob 并在 scope 空闲时生成 checkpoint。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
@Service
public class WorkspaceSyncWorker {
    private static final int BATCH_SIZE = 100;
    private static final List<WorkspaceSyncStatus> BLOCKING_STATUSES = List.of(
            WorkspaceSyncStatus.PENDING, WorkspaceSyncStatus.UPLOADING, WorkspaceSyncStatus.FAILED);

    private final WorkspaceSyncEntryRepository entryRepository;
    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceBlobStore blobStore;
    private final WorkspaceBlobObjectRepository blobRepository;
    private final WorkspaceCheckpointService checkpointService;
    private final WorkspaceVersionProperties properties;

    /**
     * 创建同步 worker。
     *
     * @param entryRepository outbox 仓储
     * @param workspaceRepository 工作区仓储
     * @param blobStore blob 存储
     * @param blobRepository blob 索引仓储
     * @param checkpointService checkpoint 服务
     * @param properties 版本配置
     */
    public WorkspaceSyncWorker(
            WorkspaceSyncEntryRepository entryRepository,
            WorkspaceRepository workspaceRepository,
            WorkspaceBlobStore blobStore,
            WorkspaceBlobObjectRepository blobRepository,
            WorkspaceCheckpointService checkpointService,
            WorkspaceVersionProperties properties) {
        this.entryRepository = entryRepository;
        this.workspaceRepository = workspaceRepository;
        this.blobStore = blobStore;
        this.blobRepository = blobRepository;
        this.checkpointService = checkpointService;
        this.properties = properties;
    }

    /**
     * 处理一个工作区批次，并为成功清空的 scope 生成 checkpoint。
     *
     * @param platformId 平台标识
     * @param workspaceId 工作区标识
     * @return 本批次完成的条目数
     */
    @Transactional
    public int processBatch(String platformId, UUID workspaceId) {
        WorkspaceConfiguration workspace = workspaceRepository.findByPlatformIdAndId(platformId, workspaceId)
                .orElseThrow(() -> new IllegalArgumentException("workspace does not exist"));
        List<WorkspaceSyncEntry> entries = claimableEntries(platformId, workspaceId);
        Set<String> changedScopes = new LinkedHashSet<>();
        int completed = processEntries(platformId, workspace, entries, changedScopes);
        checkpointChangedScopes(platformId, workspace, changedScopes);
        return completed;
    }

    /**
     * 把失败条目重新置回 pending，供手动重试 API 复用。
     *
     * @param platformId 平台标识
     * @param workspaceId 工作区标识
     * @return 重试条目数
     */
    public int retryFailed(String platformId, UUID workspaceId) {
        List<WorkspaceSyncEntry> failed = entryRepository
                .findByPlatformIdAndWorkspaceIdAndStatusOrderByCreatedAtAsc(
                        platformId, workspaceId, WorkspaceSyncStatus.FAILED);
        failed.forEach(WorkspaceSyncEntry::retry);
        entryRepository.saveAll(failed);
        return failed.size();
    }

    /**
     * 重试指定 scope 的失败条目。
     *
     * @param platformId 平台标识
     * @param workspaceId 工作区标识
     * @param scopeDir 受管目录
     * @return 重试条目数
     */
    public int retryFailed(String platformId, UUID workspaceId, String scopeDir) {
        List<WorkspaceSyncEntry> failed = entryRepository
                .findByPlatformIdAndWorkspaceIdAndScopeDirAndStatusOrderByCreatedAtAsc(
                        platformId, workspaceId, scopeDir, WorkspaceSyncStatus.FAILED);
        failed.forEach(WorkspaceSyncEntry::retry);
        entryRepository.saveAll(failed);
        return failed.size();
    }

    private List<WorkspaceSyncEntry> claimableEntries(String platformId, UUID workspaceId) {
        PageRequest page = PageRequest.of(0, BATCH_SIZE);
        Instant cutoff = Instant.now().minus(properties.getSyncClaimTimeout());
        List<WorkspaceSyncEntry> expired = entryRepository
                .findByPlatformIdAndWorkspaceIdAndStatusAndUpdatedAtBeforeOrderByCreatedAtAsc(
                        platformId, workspaceId, WorkspaceSyncStatus.UPLOADING, cutoff, page);
        List<WorkspaceSyncEntry> pending = entryRepository
                .findByPlatformIdAndWorkspaceIdAndStatusOrderByCreatedAtAsc(
                        platformId, workspaceId, WorkspaceSyncStatus.PENDING, page);
        Set<WorkspaceSyncEntry> distinct = new LinkedHashSet<>(expired);
        distinct.addAll(pending);
        return new ArrayList<>(distinct);
    }

    private int processEntries(String platformId, WorkspaceConfiguration workspace,
            List<WorkspaceSyncEntry> entries, Set<String> changedScopes) {
        int completed = 0;
        for (WorkspaceSyncEntry entry : entries) {
            entry.markUploading();
            entryRepository.saveAndFlush(entry);
            try {
                processEntry(platformId, workspace, entry);
                entry.markDone();
                entryRepository.saveAndFlush(entry);
                changedScopes.add(entry.getScopeDir());
                completed++;
            } catch (RuntimeException exception) {
                entry.markFailed();
                entryRepository.saveAndFlush(entry);
            }
        }
        return completed;
    }

    private void processEntry(String platformId, WorkspaceConfiguration workspace,
            WorkspaceSyncEntry entry) {
        if (entry.getOperation() == WorkspaceSyncOperation.DELETE) {
            return;
        }
        Path file = resolveEntryPath(workspace, entry);
        ensureFileSize(file);
        String actualHash = hash(file);
        if (!actualHash.equals(entry.getBlobHash())) {
            throw new IllegalStateException("workspace file changed before upload");
        }
        long size = size(file);
        try (InputStream input = Files.newInputStream(file)) {
            blobStore.store(platformId, entry.getBlobHash(), input, size, contentType(file));
        } catch (IOException exception) {
            throw new WorkspaceBlobStorageException(exception);
        }
        ensureBlobIndex(platformId, entry.getBlobHash(), size);
    }

    private Path resolveEntryPath(WorkspaceConfiguration workspace, WorkspaceSyncEntry entry) {
        Path root = Path.of(workspace.getPath()).toAbsolutePath().normalize();
        Path scopeRoot = root.resolve(entry.getScopeDir()).normalize();
        Path file = scopeRoot.resolve(entry.getPath()).normalize();
        if (!file.startsWith(scopeRoot) || !Files.isRegularFile(file)) {
            throw new IllegalArgumentException("workspace sync file is unavailable");
        }
        return file;
    }

    private void ensureFileSize(Path file) {
        if (size(file) > properties.getMaxBlobSize()) {
            throw new IllegalArgumentException("workspace blob size limit exceeded");
        }
    }

    private long size(Path file) {
        try {
            return Files.size(file);
        } catch (IOException exception) {
            throw new WorkspaceBlobStorageException(exception);
        }
    }

    private String contentType(Path file) {
        try {
            String detected = Files.probeContentType(file);
            return detected == null ? "application/octet-stream" : detected;
        } catch (IOException exception) {
            return "application/octet-stream";
        }
    }

    private String hash(Path file) {
        try (InputStream input = Files.newInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (IOException exception) {
            throw new WorkspaceBlobStorageException(exception);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private void ensureBlobIndex(String platformId, String hash, long size) {
        WorkspaceBlobObjectId id = new WorkspaceBlobObjectId(platformId, hash);
        WorkspaceBlobObject blob = blobRepository.findById(id)
                .orElseGet(() -> WorkspaceBlobObject.create(platformId, hash, size));
        if (blob.getSizeBytes() != size) {
            throw new IllegalStateException("workspace blob size changed for hash");
        }
        blobRepository.save(blob);
    }

    private void checkpointChangedScopes(String platformId, WorkspaceConfiguration workspace,
            Set<String> changedScopes) {
        for (String scope : changedScopes) {
            if (!hasBlockingEntries(platformId, workspace.getId(), scope)) {
                checkpointService.checkpoint(platformId, workspace.getId(), scope,
                        Path.of(workspace.getPath()).resolve(scope).normalize());
            }
        }
    }

    private boolean hasBlockingEntries(String platformId, UUID workspaceId, String scope) {
        return entryRepository.existsByPlatformIdAndWorkspaceIdAndScopeDirAndStatusIn(
                platformId, workspaceId, scope, BLOCKING_STATUSES);
    }
}
