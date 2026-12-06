package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersion;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionDraft;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionKind;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionRepository;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 在 scope 串行锁保护下把工作副本 manifest 固化为 checkpoint。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
@Service
public class WorkspaceCheckpointService {
    private static final String SYSTEM_ACTOR = "system-sync";
    private final WorkspaceDirectoryCatalog directoryCatalog = new WorkspaceDirectoryCatalog();

    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceVersionRepository versionRepository;
    private final WorkspaceManifestBuilder manifestBuilder;
    private final WorkspaceVersionManifestStore manifestStore;

    /**
     * 创建 checkpoint 服务。
     *
     * @param workspaceRepository 工作区仓储
     * @param versionRepository 版本仓储
     * @param manifestBuilder manifest 构建器
     * @param manifestStore manifest 与 blob 引用存储器
     */
    @Autowired
    public WorkspaceCheckpointService(
            WorkspaceRepository workspaceRepository,
            WorkspaceVersionRepository versionRepository,
            WorkspaceManifestBuilder manifestBuilder,
            WorkspaceVersionManifestStore manifestStore) {
        this.workspaceRepository = workspaceRepository;
        this.versionRepository = versionRepository;
        this.manifestBuilder = manifestBuilder;
        this.manifestStore = manifestStore;
    }

    /** 保留给既有单元测试和轻量调用方的仓储构造入口。 */
    public WorkspaceCheckpointService(
            WorkspaceRepository workspaceRepository,
            WorkspaceVersionRepository versionRepository,
            com.nexumcraft.platform.workspace.repository.WorkspaceVersionFileRepository fileRepository,
            com.nexumcraft.platform.workspace.repository.WorkspaceBlobObjectRepository blobRepository,
            WorkspaceManifestBuilder manifestBuilder) {
        this(workspaceRepository, versionRepository, manifestBuilder,
                new WorkspaceVersionManifestStore(versionRepository, fileRepository, blobRepository));
    }

    /**
     * 为指定 scope 创建或复用 checkpoint。
     *
     * @param platformId 平台标识
     * @param workspaceId 工作区标识
     * @param scopeDir 受管目录
     * @param scopeRoot scope 物理目录
     * @return 新建 checkpoint；manifest 未变化时为空
     */
    @Transactional
    public Optional<WorkspaceVersion> checkpoint(
            String platformId, UUID workspaceId, String scopeDir, Path scopeRoot) {
        requireManagedScope(scopeDir);
        requireWorkspace(platformId, workspaceId);
        WorkspaceManifestSnapshot snapshot = manifestBuilder.build(scopeRoot);
        ensureBaseline(platformId, workspaceId, scopeDir, snapshot);
        List<WorkspaceVersion> existing = versionRepository
                .findByPlatformIdAndWorkspaceIdAndScopeDirAndKindOrderByCreatedAtDesc(
                        platformId, workspaceId, scopeDir, WorkspaceVersionKind.CHECKPOINT);
        if (hasSameManifest(existing, snapshot)) {
            return Optional.empty();
        }
        retireExistingCheckpoints(platformId, existing);
        WorkspaceVersion version = saveVersion(platformId, workspaceId, scopeDir, snapshot);
        return Optional.of(version);
    }

    private void ensureBaseline(String platformId, UUID workspaceId, String scopeDir,
            WorkspaceManifestSnapshot snapshot) {
        List<WorkspaceVersion> baselines = versionRepository
                .findByPlatformIdAndWorkspaceIdAndScopeDirAndKindOrderByCreatedAtDesc(
                        platformId, workspaceId, scopeDir, WorkspaceVersionKind.BASELINE);
        if (baselines.isEmpty()) {
            WorkspaceVersionDraft draft = new WorkspaceVersionDraft(
                    workspaceId, scopeDir, WorkspaceVersionKind.BASELINE, 1, "基线",
                    snapshot.manifestHash(), snapshot.files().size(), snapshot.totalBytes(), SYSTEM_ACTOR);
            manifestStore.save(platformId, draft, snapshot);
        }
    }

    private void requireManagedScope(String scopeDir) {
        if (!directoryCatalog.isManagedScope(scopeDir)) {
            throw new IllegalArgumentException("workspace scope is not managed");
        }
    }

    private void requireWorkspace(String platformId, UUID workspaceId) {
        workspaceRepository.findByPlatformIdAndIdForUpdate(platformId, workspaceId)
                .orElseThrow(() -> new IllegalArgumentException("workspace does not exist"));
    }

    private boolean hasSameManifest(List<WorkspaceVersion> existing,
            WorkspaceManifestSnapshot snapshot) {
        return !existing.isEmpty()
                && existing.get(0).getManifestHash().equals(snapshot.manifestHash());
    }

    private void retireExistingCheckpoints(String platformId, List<WorkspaceVersion> existing) {
        for (WorkspaceVersion version : existing) {
            manifestStore.release(platformId, version);
        }
        versionRepository.flush();
    }

    private WorkspaceVersion saveVersion(String platformId, UUID workspaceId, String scopeDir,
            WorkspaceManifestSnapshot snapshot) {
        WorkspaceVersionDraft draft = new WorkspaceVersionDraft(
                workspaceId, scopeDir, WorkspaceVersionKind.CHECKPOINT, null, null,
                snapshot.manifestHash(), snapshot.files().size(), snapshot.totalBytes(), SYSTEM_ACTOR);
        return manifestStore.save(platformId, draft, snapshot);
    }
}
