package com.nexumcraft.platform.workspace.domain;

import java.util.UUID;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** 工作区初始化或 Agent 任务。 */
@Entity
@Table(name = "workspace_tasks")
public class WorkspaceTask extends BasePlatformEntity {
    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "task_key", nullable = false, length = 128)
    private String taskKey;

    @Column(nullable = false, length = 255)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private WorkspaceTaskStatus status;

    @Column(nullable = false)
    private Integer progress;

    @Column(nullable = false, length = 1000)
    private String message;

    @Version
    @Column(nullable = false)
    private Long version;

    protected WorkspaceTask() {
    }

    public WorkspaceTask(String platformId, UUID workspaceId, String taskKey, String title) {
        super(platformId);
        this.workspaceId = workspaceId;
        this.taskKey = taskKey;
        this.title = title;
        this.status = WorkspaceTaskStatus.QUEUED;
        this.progress = 0;
        this.message = "等待工作区任务执行。";
        this.version = 0L;
    }

    public void cancel() {
        this.status = WorkspaceTaskStatus.CANCELLED;
        this.message = "任务已取消。";
    }

    public void retry() {
        this.status = WorkspaceTaskStatus.QUEUED;
        this.progress = 0;
        this.message = "任务已重新排队。";
    }

    public UUID getWorkspaceId() { return workspaceId; }
    public String getTaskKey() { return taskKey; }
    public String getTitle() { return title; }
    public WorkspaceTaskStatus getStatus() { return status; }
    public Integer getProgress() { return progress; }
    public String getMessage() { return message; }
    public Long getVersion() { return version; }
}
