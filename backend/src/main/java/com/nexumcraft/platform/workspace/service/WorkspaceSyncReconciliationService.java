package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncOperation;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncStatus;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersion;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionFile;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionKind;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionFileRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * 对比工作副本和最近 checkpoint，补发遗漏的 outbox 变化。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
@Service
public class WorkspaceSyncReconciliationService {
    private static final List<WorkspaceSyncStatus> ACTIVE_STATUSES = List.of(
            WorkspaceSyncStatus.PENDING, WorkspaceSyncStatus.UPLOADING,
            WorkspaceSyncStatus.FAILED, WorkspaceSyncStatus.DONE);
    private final WorkspaceDirectoryCatalog directoryCatalog = new WorkspaceDirectoryCatalog();

    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceVersionRepository versionRepository;
    private final WorkspaceVersionFileRepository fileRepository;
    private final WorkspaceManifestBuilder manifestBuilder;
    private final WorkspaceSyncService syncService;

    /**
     * 创建对账服务。
     *
     * @param workspaceRepository 工作区仓储
     * @param versionRepository 版本仓储
     * @param fileRepository manifest 仓储
     * @param manifestBuilder manifest 构建器
     * @param syncService outbox 服务
     */
    public WorkspaceSyncReconciliationService(
            WorkspaceRepository workspaceRepository,
            WorkspaceVersionRepository versionRepository,
            WorkspaceVersionFileRepository fileRepository,
            WorkspaceManifestBuilder manifestBuilder,
            WorkspaceSyncService syncService) {
        this.workspaceRepository = workspaceRepository;
        this.versionRepository = versionRepository;
        this.fileRepository = fileRepository;
        this.manifestBuilder = manifestBuilder;
        this.syncService = syncService;
    }

    /**
     * 对账一个工作区的两个受管目录。
     *
     * @param platformId 平台标识
     * @param workspaceId 工作区标识
     * @return 新补发的 outbox 数量
     */
    public int reconcile(String platformId, UUID workspaceId) {
        WorkspaceConfiguration workspace = workspaceRepository.findByPlatformIdAndId(platformId, workspaceId)
                .orElseThrow(() -> new IllegalArgumentException("workspace does not exist"));
        int enqueued = 0;
        for (String scope : directoryCatalog.managedScopeNames()) {
            enqueued += reconcileScope(platformId, workspace, scope);
        }
        return enqueued;
    }

    /**
     * Agent 任务完成后的即时同步钩子；实际任务执行器可直接调用此方法，定时对账仍作兜底。
     *
     * @param platformId 平台标识
     * @param workspaceId 工作区标识
     * @return 新补发的 outbox 数量
     */
    public int onAgentTaskCompleted(String platformId, UUID workspaceId) {
        return reconcile(platformId, workspaceId);
    }

    private int reconcileScope(String platformId, WorkspaceConfiguration workspace, String scope) {
        if (hasActiveEntries(platformId, workspace.getId(), scope)) {
            return 0;
        }
        Path root = Path.of(workspace.getPath()).toAbsolutePath().normalize();
        Path scopeRoot = root.resolve(scope).normalize();
        Map<String, WorkspaceManifestFile> current = currentFiles(scopeRoot);
        Map<String, WorkspaceManifestFile> previous = latestFiles(platformId, workspace.getId(), scope);
        int enqueued = enqueueChangedFiles(platformId, workspace, scope, current, previous);
        return enqueued + enqueueDeletedFiles(platformId, workspace, scope, current, previous);
    }

    private boolean hasActiveEntries(String platformId, UUID workspaceId, String scope) {
        return syncService.hasActiveEntries(platformId, workspaceId, scope, ACTIVE_STATUSES);
    }

    private Map<String, WorkspaceManifestFile> currentFiles(Path scopeRoot) {
        if (!Files.isDirectory(scopeRoot)) {
            return Map.of();
        }
        return manifestBuilder.build(scopeRoot).files().stream()
                .collect(java.util.stream.Collectors.toMap(WorkspaceManifestFile::path, file -> file));
    }

    private Map<String, WorkspaceManifestFile> latestFiles(String platformId, UUID workspaceId,
            String scope) {
        List<WorkspaceVersion> versions = versionRepository
                .findByPlatformIdAndWorkspaceIdAndScopeDirAndKindOrderByCreatedAtDesc(
                        platformId, workspaceId, scope, WorkspaceVersionKind.CHECKPOINT);
        if (versions.isEmpty()) {
            return Map.of();
        }
        return fileRepository.findByVersionIdOrderByPath(versions.get(0).getId()).stream()
                .collect(java.util.stream.Collectors.toMap(WorkspaceVersionFile::getPath,
                        file -> new WorkspaceManifestFile(file.getPath(), file.getBlobHash(), file.getSizeBytes())));
    }

    private int enqueueChangedFiles(String platformId, WorkspaceConfiguration workspace, String scope,
            Map<String, WorkspaceManifestFile> current, Map<String, WorkspaceManifestFile> previous) {
        int enqueued = 0;
        for (WorkspaceManifestFile file : current.values()) {
            WorkspaceManifestFile old = previous.get(file.path());
            if (old == null || !sameFile(old, file)) {
                syncService.enqueueFileChange(platformId, workspace.getId(), Path.of(workspace.getPath()),
                        scope + "/" + file.path(), WorkspaceSyncOperation.UPSERT);
                enqueued++;
            }
        }
        return enqueued;
    }

    private int enqueueDeletedFiles(String platformId, WorkspaceConfiguration workspace, String scope,
            Map<String, WorkspaceManifestFile> current, Map<String, WorkspaceManifestFile> previous) {
        int enqueued = 0;
        for (String path : previous.keySet()) {
            if (!current.containsKey(path)) {
                syncService.enqueueFileChange(platformId, workspace.getId(), Path.of(workspace.getPath()),
                        scope + "/" + path, WorkspaceSyncOperation.DELETE);
                enqueued++;
            }
        }
        return enqueued;
    }

    private boolean sameFile(WorkspaceManifestFile left, WorkspaceManifestFile right) {
        return left.hash().equals(right.hash()) && left.sizeBytes() == right.sizeBytes();
    }
}
