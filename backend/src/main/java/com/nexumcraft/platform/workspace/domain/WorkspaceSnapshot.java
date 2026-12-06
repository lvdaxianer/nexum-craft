package com.nexumcraft.platform.workspace.domain;

import java.util.UUID;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** 工作区文件快照元数据。 */
@Entity
@Table(name = "workspace_snapshots")
public class WorkspaceSnapshot extends BasePlatformEntity {
    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(nullable = false, length = 128)
    private String name;

    @Column(name = "snapshot_path", nullable = false, length = 1024)
    private String path;

    @Column(name = "size_bytes", nullable = false)
    private Long sizeBytes;

    protected WorkspaceSnapshot() {
    }

    public WorkspaceSnapshot(String platformId, UUID workspaceId, String name, String path, long sizeBytes) {
        super(platformId);
        this.workspaceId = workspaceId;
        this.name = name;
        this.path = path;
        this.sizeBytes = sizeBytes;
    }

    public void assignPath(String path) {
        this.path = path;
    }

    public UUID getWorkspaceId() { return workspaceId; }
    public String getName() { return name; }
    public String getPath() { return path; }
    public Long getSizeBytes() { return sizeBytes; }
}
