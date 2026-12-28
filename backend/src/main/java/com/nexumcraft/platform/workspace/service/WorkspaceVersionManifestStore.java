package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.workspace.domain.WorkspaceBlobObject;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersion;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionDraft;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionFile;
import com.nexumcraft.platform.workspace.repository.WorkspaceBlobObjectRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionFileRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionRepository;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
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
        ensureBlobIndexes(platformId, snapshot.files());
        List<WorkspaceVersionFile> files = snapshot.files().stream().map(file ->
                WorkspaceVersionFile.create(version.getId(), file.path(), file.hash(), file.sizeBytes()))
                .toList();
        fileRepository.saveAll(files);
        return version;
    }

    /** 释放版本的 manifest 引用并删除版本记录。 */
    public void release(String platformId, WorkspaceVersion version) {
        List<WorkspaceVersionFile> files = fileRepository.findByVersionIdOrderByPath(version.getId());
        if (!files.isEmpty()) {
            Map<String, Long> releaseCounts = files.stream().collect(Collectors.groupingBy(
                    WorkspaceVersionFile::getBlobHash, Collectors.counting()));
            List<WorkspaceBlobObject> blobs = blobRepository.findByPlatformIdAndHashIn(
                    platformId, releaseCounts.keySet());
            blobs.forEach(blob -> releaseBlob(blob, releaseCounts.getOrDefault(blob.getHash(), 0L)));
            blobRepository.saveAll(blobs);
        }
        versionRepository.delete(version);
    }

    private void ensureBlobIndexes(String platformId, List<WorkspaceManifestFile> files) {
        if (files.isEmpty()) return;
        List<String> hashes = files.stream().map(WorkspaceManifestFile::hash).distinct().toList();
        Map<String, WorkspaceBlobObject> indexed = blobRepository
                .findByPlatformIdAndHashIn(platformId, hashes).stream()
                .collect(Collectors.toMap(WorkspaceBlobObject::getHash, Function.identity()));
        Map<String, Long> referenceCounts = files.stream().collect(Collectors.groupingBy(
                WorkspaceManifestFile::hash, Collectors.counting()));
        Map<String, WorkspaceManifestFile> firstByHash = files.stream().collect(Collectors.toMap(
                WorkspaceManifestFile::hash, Function.identity(), (left, right) -> left));
        List<WorkspaceBlobObject> changed = referenceCounts.keySet().stream().map(hash -> {
                    WorkspaceManifestFile file = firstByHash.get(hash);
                    WorkspaceBlobObject blob = indexed.get(file.hash());
                    if (blob == null) blob = WorkspaceBlobObject.create(platformId, file.hash(), file.sizeBytes());
                    if (blob.getSizeBytes() != file.sizeBytes()) {
                        throw new IllegalStateException("workspace blob size changed for hash");
                    }
                    blob.adjustRefCount(Math.toIntExact(referenceCounts.get(hash)));
                    return blob;
                }).toList();
        blobRepository.saveAll(changed);
    }

    private void releaseBlob(WorkspaceBlobObject blob, long count) {
        blob.adjustRefCount(-Math.toIntExact(count));
    }
}
