package com.nexumcraft.platform.workspace.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * 工作区异步同步 outbox 条目。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
@Entity
@Table(name = "workspace_sync_entries")
public class WorkspaceSyncEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "platform_id", nullable = false, length = 128)
    private String platformId;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "scope_dir", nullable = false, length = 64)
    private String scopeDir;

    @Convert(converter = WorkspaceSyncOperationConverter.class)
    @Column(name = "op", nullable = false, length = 8)
    private WorkspaceSyncOperation operation;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String path;

    @Column(name = "blob_hash", length = 64)
    private String blobHash;

    @Convert(converter = WorkspaceSyncStatusConverter.class)
    @Column(nullable = false, length = 16)
    private WorkspaceSyncStatus status;

    @Column(name = "retry_count", nullable = false)
    private int retryCount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected WorkspaceSyncEntry() {
    }

    private WorkspaceSyncEntry(String platformId, UUID workspaceId, String scopeDir,
            WorkspaceSyncOperation operation, String path, String blobHash) {
        validate(platformId, workspaceId, scopeDir, operation, path, blobHash);
        Instant now = Instant.now();
        this.platformId = platformId;
        this.workspaceId = workspaceId;
        this.scopeDir = scopeDir;
        this.operation = operation;
        this.path = path;
        this.blobHash = blobHash;
        status = WorkspaceSyncStatus.PENDING;
        createdAt = now;
        updatedAt = now;
    }

    /**
     * 创建待处理同步条目。
     *
     * @param platformId 平台标识
     * @param workspaceId 工作区标识
     * @param scopeDir 受管目录
     * @param operation 同步操作
     * @param path 文件路径
     * @param blobHash 内容摘要，删除操作为空
     * @return outbox 条目
     */
    public static WorkspaceSyncEntry create(String platformId, UUID workspaceId, String scopeDir,
            WorkspaceSyncOperation operation, String path, String blobHash) {
        return new WorkspaceSyncEntry(platformId, workspaceId, scopeDir, operation, path, blobHash);
    }

    /** @return 数据库标识 */
    public Long getId() {
        return id;
    }

    /** @return 平台标识 */
    public String getPlatformId() {
        return platformId;
    }

    /** @return 工作区标识 */
    public UUID getWorkspaceId() {
        return workspaceId;
    }

    /** @return 受管目录 */
    public String getScopeDir() {
        return scopeDir;
    }

    /** @return 同步操作 */
    public WorkspaceSyncOperation getOperation() {
        return operation;
    }

    /** @return 文件路径 */
    public String getPath() {
        return path;
    }

    /** @return 内容摘要 */
    public String getBlobHash() {
        return blobHash;
    }

    /** @return 同步状态 */
    public WorkspaceSyncStatus getStatus() {
        return status;
    }

    /** @return 重试次数 */
    public int getRetryCount() {
        return retryCount;
    }

    /** @return 创建时间 */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /** @return 最后更新时间 */
    public Instant getUpdatedAt() {
        return updatedAt;
    }

    /** 将 pending 或过期 uploading 条目声明为当前 worker 正在处理。 */
    public void markUploading() {
        requireStatus(WorkspaceSyncStatus.PENDING, WorkspaceSyncStatus.UPLOADING);
        status = WorkspaceSyncStatus.UPLOADING;
        updatedAt = Instant.now();
    }

    /** 将已完成 blob 上传的条目标记为完成。 */
    public void markDone() {
        requireStatus(WorkspaceSyncStatus.UPLOADING);
        status = WorkspaceSyncStatus.DONE;
        updatedAt = Instant.now();
    }

    /** 将处理失败的条目标记为可观测失败，并累计重试次数。 */
    public void markFailed() {
        requireStatus(WorkspaceSyncStatus.UPLOADING);
        status = WorkspaceSyncStatus.FAILED;
        retryCount++;
        updatedAt = Instant.now();
    }

    /** 将失败或过期条目重新放回待处理队列。 */
    public void retry() {
        requireStatus(WorkspaceSyncStatus.FAILED, WorkspaceSyncStatus.UPLOADING);
        status = WorkspaceSyncStatus.PENDING;
        updatedAt = Instant.now();
    }

    private void requireStatus(WorkspaceSyncStatus... allowed) {
        for (WorkspaceSyncStatus value : allowed) {
            if (status == value) {
                return;
            }
        }
        throw new IllegalStateException("invalid workspace sync entry transition");
    }

    private static void validate(String platformId, UUID workspaceId, String scopeDir,
            WorkspaceSyncOperation operation, String path, String blobHash) {
        boolean validPath = path != null && !path.isBlank();
        boolean validScope = "references".equals(scopeDir) || "artifacts".equals(scopeDir)
                || "git".equals(scopeDir);
        boolean validBlob = operation == WorkspaceSyncOperation.DELETE
                ? blobHash == null : blobHash != null && !blobHash.isBlank();
        if (platformId == null || platformId.isBlank() || workspaceId == null || !validScope
                || operation == null || !validPath || !validBlob) {
            throw new IllegalArgumentException("invalid workspace sync entry");
        }
    }
}
