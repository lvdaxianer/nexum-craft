package com.nexumcraft.platform.workspace.domain;

import java.util.UUID;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import com.nexumcraft.platform.project.domain.ProjectType;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.util.List;

/** 平台范围内的工作区配置。 */
@Entity
@Table(name = "workspaces")
public class WorkspaceConfiguration extends BasePlatformEntity {
    @Column(name = "project_id", nullable = false)
    private UUID projectId;

    @Column(nullable = false, length = 128)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "workspace_type", nullable = false, length = 32)
    private ProjectType type;

    @Column(nullable = false, length = 128)
    private String branch;

    @Column(name = "root_path", nullable = false, length = 1024)
    private String path;

    @Column(name = "baseline_key", nullable = false, length = 128)
    private String baselineKey;

    @Column(name = "storage_mode", nullable = false, length = 32)
    private String storageMode;

    @Convert(converter = WorkspaceTagsConverter.class)
    @Column(nullable = false, length = 2000)
    private List<String> tags;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private WorkspaceStatus status;

    @Version
    @Column(nullable = false)
    private Long version;

    @Column(nullable = false)
    private boolean archived;

    protected WorkspaceConfiguration() {
    }

    public WorkspaceConfiguration(
            String platformId, UUID projectId, String name, ProjectType type,
            String branch, String path, List<String> tags) {
        super(platformId);
        this.projectId = projectId;
        this.name = name;
        this.type = type;
        this.branch = branch;
        this.path = path;
        this.baselineKey = "";
        this.storageMode = WorkspaceStorageMode.DIRECT.name();
        this.tags = List.copyOf(tags);
        this.status = WorkspaceStatus.READY;
        this.version = 0L;
        this.archived = false;
    }

    public void updateStatus(WorkspaceStatus nextStatus) {
        this.status = nextStatus;
    }

    /** 标记工作区进入可重试的删除中状态。 */
    public void markDeleting() {
        this.status = WorkspaceStatus.DELETING;
    }

    public boolean isDeleting() { return status == WorkspaceStatus.DELETING; }

    /**
     * 修改工作区名称。
     *
     * @param nextName 规范化后的新名称
     * @author lvdaxianer@yeah.net
     * @date 2026-12-14
     */
    public void rename(String nextName) {
        this.name = nextName;
    }

    public void assignPath(String path) {
        this.path = path;
    }

    public void assignStorage(String baselineKey, WorkspaceStorageMode mode) {
        this.baselineKey = baselineKey == null ? "" : baselineKey;
        this.storageMode = (mode == null ? WorkspaceStorageMode.DIRECT : mode).name();
    }

    public UUID getProjectId() { return projectId; }
    public String getName() { return name; }
    public ProjectType getType() { return type; }
    public String getBranch() { return branch; }
    public String getPath() { return path; }
    public String getBaselineKey() { return baselineKey; }
    public WorkspaceStorageMode getStorageMode() {
        try {
            return WorkspaceStorageMode.valueOf(storageMode);
        } catch (RuntimeException exception) {
            return WorkspaceStorageMode.DIRECT;
        }
    }
    public List<String> getTags() { return tags; }
    public WorkspaceStatus getStatus() { return status; }
    public Long getVersion() { return version; }
    public boolean isArchived() { return archived; }
    public void archive() { archived = true; }
    public void restore() { archived = false; }
}
