package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.session.repository.SessionBindingRepository;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceSnapshotRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceSyncEntryRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceTaskRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 管理工作区删除状态与数据库资源的幂等收口。 */
@Service
public class WorkspaceDeletionLifecycleService {
    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceAccessPolicy accessPolicy;
    private final WorkspaceSnapshotRepository snapshotRepository;
    private final WorkspaceTaskRepository taskRepository;
    private final WorkspaceSyncEntryRepository syncEntryRepository;
    private final WorkspaceVersionRepository versionRepository;
    private final WorkspaceVersionManifestStore manifestStore;
    private final SessionBindingRepository sessionBindingRepository;
    private final PlatformProperties platformProperties;

    public WorkspaceDeletionLifecycleService(
            WorkspaceRepository workspaceRepository,
            WorkspaceAccessPolicy accessPolicy,
            WorkspaceSnapshotRepository snapshotRepository,
            WorkspaceTaskRepository taskRepository,
            WorkspaceSyncEntryRepository syncEntryRepository,
            WorkspaceVersionRepository versionRepository,
            WorkspaceVersionManifestStore manifestStore,
            SessionBindingRepository sessionBindingRepository,
            PlatformProperties platformProperties) {
        this.workspaceRepository = workspaceRepository;
        this.accessPolicy = accessPolicy;
        this.snapshotRepository = snapshotRepository;
        this.taskRepository = taskRepository;
        this.syncEntryRepository = syncEntryRepository;
        this.versionRepository = versionRepository;
        this.manifestStore = manifestStore;
        this.sessionBindingRepository = sessionBindingRepository;
        this.platformProperties = platformProperties;
    }

    /** 先持久化删除中状态，使外部清理失败后可以安全重试。 */
    @Transactional
    public WorkspaceConfiguration begin(AuthenticatedUser actor, UUID workspaceId) {
        accessPolicy.requireWorkspace(actor, workspaceId);
        WorkspaceConfiguration workspace = workspaceRepository
                .findByPlatformIdAndIdForUpdate(platformId(), workspaceId)
                .orElseThrow(() -> new WorkspaceException(
                        com.nexumcraft.platform.common.api.ApiErrorCode.NOT_FOUND));
        if (!workspace.isDeleting()) {
            workspace.markDeleting();
            workspaceRepository.saveAndFlush(workspace);
        }
        return workspace;
    }

    /** 删除数据库资源；重复执行只处理仍然存在的资源。 */
    @Transactional
    public void finalizeDeletion(UUID workspaceId) {
        WorkspaceConfiguration workspace = workspaceRepository
                .findByPlatformIdAndIdForUpdate(platformId(), workspaceId)
                .orElse(null);
        if (workspace == null) return;
        sessionBindingRepository.findByPlatformIdAndWorkspaceId(platformId(), workspaceId)
                .ifPresent(sessionBindingRepository::delete);
        snapshotRepository.deleteAll(snapshotRepository.findByPlatformIdAndWorkspaceId(platformId(), workspaceId));
        taskRepository.deleteAll(taskRepository.findByPlatformIdAndWorkspaceId(platformId(), workspaceId));
        syncEntryRepository.deleteAll(syncEntryRepository.findByPlatformIdAndWorkspaceId(
                platformId(), workspaceId));
        versionRepository.findByPlatformIdAndWorkspaceId(platformId(), workspaceId)
                .forEach(version -> manifestStore.release(platformId(), version));
        workspaceRepository.delete(workspace);
    }

    private String platformId() {
        return platformProperties.getPlatformId();
    }
}
