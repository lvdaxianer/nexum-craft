package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.workspace.domain.WorkspaceBlobObject;
import com.nexumcraft.platform.workspace.domain.WorkspaceBlobObjectId;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersion;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionDraft;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionFile;
import com.nexumcraft.platform.workspace.repository.WorkspaceBlobObjectRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionFileRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionRepository;
import java.util.List;
import org.springframework.stereotype.Component;

/** 统一写入版本 manifest 并维护 blob 引用计数。 */
@Component
public class WorkspaceVersionManifestStore {
    private final WorkspaceVersionRepository versionRepository;
    private final WorkspaceVersionFileRepository fileRepository;
    private final WorkspaceBlobObjectRepository blobRepository;

    /**
     * 创建 manifest 存储器。
     *
     * @param versionRepository 版本仓储
     * @param fileRepository manifest 仓储
     * @param blobRepository blob 仓储
     */
    public WorkspaceVersionManifestStore(
            WorkspaceVersionRepository versionRepository,
            WorkspaceVersionFileRepository fileRepository,
            WorkspaceBlobObjectRepository blobRepository) {
        this.versionRepository = versionRepository;
        this.fileRepository = fileRepository;
        this.blobRepository = blobRepository;
    }

    /** 保存完整版本及其 manifest。 */
    public WorkspaceVersion save(
            String platformId, WorkspaceVersionDraft draft, WorkspaceManifestSnapshot snapshot) {
        WorkspaceVersion version = versionRepository.saveAndFlush(
                WorkspaceVersion.create(platformId, draft));
        List<WorkspaceVersionFile> files = snapshot.files().stream()
                .map(file -> {
                    ensureBlobIndex(platformId, file);
                    return WorkspaceVersionFile.create(
                            version.getId(), file.path(), file.hash(), file.sizeBytes());
                })
                .toList();
        fileRepository.saveAll(files);
        return version;
    }

    /** 释放版本的 manifest 引用并删除版本记录。 */
    public void release(String platformId, WorkspaceVersion version) {
        for (WorkspaceVersionFile file : fileRepository.findByVersionIdOrderByPath(version.getId())) {
            blobRepository.findById(new WorkspaceBlobObjectId(platformId, file.getBlobHash()))
                    .ifPresent(blob -> releaseBlob(blob));
        }
        versionRepository.delete(version);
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

    private void releaseBlob(WorkspaceBlobObject blob) {
        blob.adjustRefCount(-1);
        blobRepository.save(blob);
    }
}
