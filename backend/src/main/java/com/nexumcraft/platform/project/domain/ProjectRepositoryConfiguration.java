package com.nexumcraft.platform.project.domain;

import java.util.UUID;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/** 项目内一个独立 Git 仓库的来源、分支和工作区目录配置。 */
@Entity
@Table(name = "project_repositories")
public class ProjectRepositoryConfiguration extends BasePlatformEntity {
    @Column(name = "project_id", nullable = false)
    private UUID projectId;

    @Column(nullable = false, length = 512)
    private String source;

    @Column(length = 128)
    private String purpose;

    @Column(nullable = false, length = 128)
    private String branch;

    @Column(name = "directory_name", nullable = false, length = 128)
    private String directoryName;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ProjectRepositoryPreparationStatus status;

    @Column(name = "error_code", length = 64)
    private String errorCode;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(nullable = false)
    private boolean retryable;

    protected ProjectRepositoryConfiguration() {
    }

    /**
     * 创建项目 Git 仓库配置。
     *
     * @param platformId 平台标识
     * @param projectId 项目标识
     * @param source Git 来源
     * @param purpose 仓库用途
     * @param branch 初始分支
     * @param directoryName 工作区内的仓库目录名
     * @param sortOrder 稳定顺序
     * @author lvdaxianer@yeah.net
     * @date 2026-12-18
     */
    public ProjectRepositoryConfiguration(
            String platformId, UUID projectId, String source, String purpose,
            String branch, String directoryName, int sortOrder) {
        super(platformId);
        this.projectId = projectId;
        this.source = source;
        this.purpose = purpose;
        this.branch = branch;
        this.directoryName = directoryName;
        this.sortOrder = sortOrder;
        this.status = ProjectRepositoryPreparationStatus.PENDING;
        this.retryable = true;
    }

    public void markProcessing() {
        status = ProjectRepositoryPreparationStatus.PROCESSING;
        errorCode = null;
        errorMessage = null;
        retryable = true;
    }

    public void markReady() {
        status = ProjectRepositoryPreparationStatus.READY;
        errorCode = null;
        errorMessage = null;
        retryable = false;
    }

    public void markFailed(String errorCode, String errorMessage, boolean retryable) {
        status = ProjectRepositoryPreparationStatus.FAILED;
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
        this.retryable = retryable;
    }

    public UUID getProjectId() { return projectId; }
    public String getSource() { return source; }
    public String getPurpose() { return purpose; }
    public String getBranch() { return branch; }
    public String getDirectoryName() { return directoryName; }
    public int getSortOrder() { return sortOrder; }
    public ProjectRepositoryPreparationStatus getStatus() { return status; }
    public String getErrorCode() { return errorCode; }
    public String getErrorMessage() { return errorMessage; }
    public boolean isRetryable() { return retryable; }
}
