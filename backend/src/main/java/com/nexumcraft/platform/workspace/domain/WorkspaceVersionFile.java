package com.nexumcraft.platform.workspace.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.util.UUID;

/**
 * 工作区版本的不可变 manifest 条目。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
@Entity
@Table(name = "workspace_version_files")
@IdClass(WorkspaceVersionFileId.class)
public class WorkspaceVersionFile {
    @Id
    @Column(name = "version_id", nullable = false)
    private UUID versionId;

    @Id
    @Column(nullable = false, columnDefinition = "TEXT")
    private String path;

    @Column(name = "blob_hash", nullable = false, length = 64)
    private String blobHash;

    @Column(name = "size_bytes", nullable = false)
    private long sizeBytes;

    protected WorkspaceVersionFile() {
    }

    private WorkspaceVersionFile(UUID versionId, String path, String blobHash, long sizeBytes) {
        if (versionId == null || path == null || path.isBlank() || blobHash == null
                || blobHash.isBlank() || sizeBytes < 0) {
            throw new IllegalArgumentException("invalid workspace version file");
        }
        this.versionId = versionId;
        this.path = path;
        this.blobHash = blobHash;
        this.sizeBytes = sizeBytes;
    }

    /**
     * 创建 manifest 条目。
     *
     * @param versionId 版本标识
     * @param path 虚拟路径
     * @param blobHash 内容摘要
     * @param sizeBytes 文件大小
     * @return manifest 条目
     */
    public static WorkspaceVersionFile create(
            UUID versionId, String path, String blobHash, long sizeBytes) {
        return new WorkspaceVersionFile(versionId, path, blobHash, sizeBytes);
    }

    /**
     * 返回版本标识。
     *
     * @return 版本标识
     */
    public UUID getVersionId() {
        return versionId;
    }

    /**
     * 返回虚拟路径。
     *
     * @return 虚拟路径
     */
    public String getPath() {
        return path;
    }

    /**
     * 返回内容摘要。
     *
     * @return 内容摘要
     */
    public String getBlobHash() {
        return blobHash;
    }

    /**
     * 返回文件大小。
     *
     * @return 文件大小
     */
    public long getSizeBytes() {
        return sizeBytes;
    }
}
