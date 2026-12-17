package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncEntry;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncStatus;
import com.nexumcraft.platform.workspace.repository.WorkspaceSyncEntryRepository;
import com.nexumcraft.platform.workspace.web.WorkspaceSyncRetryResponse;
import com.nexumcraft.platform.workspace.web.WorkspaceSyncStatusResponse;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 工作区同步状态查询和失败重试服务。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
@Service
public class WorkspaceSyncStatusService {
    private final WorkspaceDirectoryCatalog directoryCatalog = new WorkspaceDirectoryCatalog();
    private final PlatformProperties platformProperties;
    private final WorkspaceAccessPolicy accessPolicy;
    private final WorkspaceSyncEntryRepository entryRepository;
    private final WorkspaceSyncWorker worker;

    /**
     * 创建同步状态服务。
     *
     * @param platformProperties 平台配置
     * @param accessPolicy 工作区访问策略
     * @param entryRepository outbox 仓储
     * @param worker 同步 worker
     */
    public WorkspaceSyncStatusService(
            PlatformProperties platformProperties,
            WorkspaceAccessPolicy accessPolicy,
            WorkspaceSyncEntryRepository entryRepository,
            WorkspaceSyncWorker worker) {
        this.platformProperties = platformProperties;
        this.accessPolicy = accessPolicy;
        this.entryRepository = entryRepository;
        this.worker = worker;
    }

    /**
     * 查询两个受管 scope 的同步状态。
     *
     * @param workspaceId 工作区标识
     * @return scope 状态
     */
    @Transactional(readOnly = true)
    public List<WorkspaceSyncStatusResponse> status(UUID workspaceId) {
        accessPolicy.requireActiveWorkspace(workspaceId);
        return directoryCatalog.managedScopeNames().stream()
                .map(scope -> statusFor(workspaceId, scope)).toList();
    }

    /** 按当前主体查询工作区同步状态。 */
    @Transactional(readOnly = true)
    public List<WorkspaceSyncStatusResponse> status(AuthenticatedUser actor, UUID workspaceId) {
        accessPolicy.requireActiveWorkspace(actor, workspaceId);
        return status(workspaceId);
    }

    /**
     * 重试指定 scope 的失败同步条目。
     *
     * @param workspaceId 工作区标识
     * @param scopeDir 受管目录
     * @return 重试结果
     */
    @Transactional
    public WorkspaceSyncRetryResponse retry(UUID workspaceId, String scopeDir) {
        validateScope(scopeDir);
        accessPolicy.requireActiveWorkspace(workspaceId);
        String platformId = platformProperties.getPlatformId();
        int retried = worker.retryFailed(platformId, workspaceId, scopeDir);
        return new WorkspaceSyncRetryResponse(scopeDir, retried, statusFor(workspaceId, scopeDir));
    }

    /** 按当前主体重试工作区同步。 */
    @Transactional
    public WorkspaceSyncRetryResponse retry(
            AuthenticatedUser actor, UUID workspaceId, String scopeDir) {
        accessPolicy.requireActiveWorkspace(actor, workspaceId);
        return retry(workspaceId, scopeDir);
    }

    private WorkspaceSyncStatusResponse statusFor(UUID workspaceId, String scopeDir) {
        List<WorkspaceSyncEntry> entries = entryRepository
                .findByPlatformIdAndWorkspaceIdAndScopeDirOrderByUpdatedAtDesc(
                        platformProperties.getPlatformId(), workspaceId, scopeDir);
        long pending = entries.stream().filter(this::isPending).count();
        long failed = entries.stream().filter(entry -> entry.getStatus() == WorkspaceSyncStatus.FAILED).count();
        Instant lastSyncedAt = entries.stream()
                .filter(entry -> entry.getStatus() == WorkspaceSyncStatus.DONE)
                .map(WorkspaceSyncEntry::getUpdatedAt)
                .findFirst()
                .orElse(null);
        return new WorkspaceSyncStatusResponse(scopeDir, state(pending, failed), pending,
                lastSyncedAt, failed);
    }

    private boolean isPending(WorkspaceSyncEntry entry) {
        return entry.getStatus() == WorkspaceSyncStatus.PENDING
                || entry.getStatus() == WorkspaceSyncStatus.UPLOADING;
    }

    private String state(long pending, long failed) {
        if (failed > 0) {
            return "failed";
        }
        return pending > 0 ? "syncing" : "synced";
    }

    private void validateScope(String scopeDir) {
        if (!directoryCatalog.isManagedScope(scopeDir)) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR,
                    java.util.Map.of("field", "scopeDir"));
        }
    }
}
