package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.workspace.domain.WorkspaceBlobObject;
import com.nexumcraft.platform.workspace.domain.WorkspaceBlobObjectId;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersion;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionDraft;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionFile;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionKind;
import com.nexumcraft.platform.workspace.repository.WorkspaceBlobObjectRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionFileRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionRepository;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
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
    private static final List<String> MANAGED_SCOPES = List.of("references", "artifacts");

    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceVersionRepository versionRepository;
    private final WorkspaceVersionFileRepository fileRepository;
    private final WorkspaceBlobObjectRepository blobRepository;
    private final WorkspaceManifestBuilder manifestBuilder;

    /**
     * 创建 checkpoint 服务。
     *
     * @param workspaceRepository 工作区仓储
     * @param versionRepository 版本仓储
     * @param fileRepository manifest 仓储
     * @param blobRepository blob 索引仓储
     * @param manifestBuilder manifest 构建器
     */
    public WorkspaceCheckpointService(
            WorkspaceRepository workspaceRepository,
            WorkspaceVersionRepository versionRepository,
            WorkspaceVersionFileRepository fileRepository,
            WorkspaceBlobObjectRepository blobRepository,
            WorkspaceManifestBuilder manifestBuilder) {
        this.workspaceRepository = workspaceRepository;
        this.versionRepository = versionRepository;
        this.fileRepository = fileRepository;
        this.blobRepository = blobRepository;
        this.manifestBuilder = manifestBuilder;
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
        List<WorkspaceVersion> existing = versionRepository
                .findByPlatformIdAndWorkspaceIdAndScopeDirAndKindOrderByCreatedAtDesc(
                        platformId, workspaceId, scopeDir, WorkspaceVersionKind.CHECKPOINT);
        if (hasSameManifest(existing, snapshot)) {
            return Optional.empty();
        }
        retireExistingCheckpoints(platformId, existing);
        WorkspaceVersion version = saveVersion(platformId, workspaceId, scopeDir, snapshot);
        saveFilesAndReferences(platformId, version, snapshot.files());
        return Optional.of(version);
    }

    private void requireManagedScope(String scopeDir) {
        if (!MANAGED_SCOPES.contains(scopeDir)) {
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
            for (WorkspaceVersionFile file : fileRepository.findByVersionIdOrderByPath(version.getId())) {
                blobRepository.findById(new WorkspaceBlobObjectId(platformId, file.getBlobHash()))
                        .ifPresent(blob -> decrementReference(blob));
            }
            versionRepository.delete(version);
        }
        versionRepository.flush();
    }

    private void decrementReference(WorkspaceBlobObject blob) {
        blob.adjustRefCount(-1);
        blobRepository.save(blob);
    }

    private WorkspaceVersion saveVersion(String platformId, UUID workspaceId, String scopeDir,
            WorkspaceManifestSnapshot snapshot) {
        WorkspaceVersionDraft draft = new WorkspaceVersionDraft(
                workspaceId, scopeDir, WorkspaceVersionKind.CHECKPOINT, null, null,
                snapshot.manifestHash(), snapshot.files().size(), snapshot.totalBytes(), SYSTEM_ACTOR);
        return versionRepository.saveAndFlush(WorkspaceVersion.create(platformId, draft));
    }

    private void saveFilesAndReferences(String platformId, WorkspaceVersion version,
            List<WorkspaceManifestFile> files) {
        List<WorkspaceVersionFile> versionFiles = files.stream()
                .map(file -> {
                    ensureBlobIndex(platformId, file);
                    return WorkspaceVersionFile.create(
                            version.getId(), file.path(), file.hash(), file.sizeBytes());
                })
                .toList();
        fileRepository.saveAll(versionFiles);
    }

    private void ensureBlobIndex(String platformId, WorkspaceManifestFile file) {
        WorkspaceBlobObjectId id = new WorkspaceBlobObjectId(platformId, file.hash());
        WorkspaceBlobObject blob = blobRepository.findById(id)
                .orElseGet(() -> WorkspaceBlobObject.create(platformId, file.hash(), file.sizeBytes()));
        if (blob.getSizeBytes() != file.sizeBytes()) {
            throw new IllegalStateException("workspace blob size changed for hash");
        }
        blob.adjustRefCount(1);
        blobRepository.save(blob);
    }
}
