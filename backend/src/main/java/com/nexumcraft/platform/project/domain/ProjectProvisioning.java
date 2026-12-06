package com.nexumcraft.platform.project.domain;

import java.util.UUID;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** 项目初始化 Saga 的持久化检查点。 */
@Entity
@Table(name = "project_provisionings")
public class ProjectProvisioning extends BasePlatformEntity {
    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "request_fingerprint", nullable = false, length = 128)
    private String requestFingerprint;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ProjectProvisioningStatus status;

    @Column(nullable = false, length = 32)
    private String checkpoint;

    @Column(name = "project_id")
    private UUID projectId;

    @Column(name = "workspace_id")
    private UUID workspaceId;

    @Column(name = "session_id", length = 128)
    private String sessionId;

    @Column(name = "error_code", length = 64)
    private String errorCode;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(nullable = false)
    private boolean retryable;

    @Column(nullable = false)
    private int attempt;

    @Version
    @Column(nullable = false)
    private Long version;

    protected ProjectProvisioning() {
    }

    public ProjectProvisioning(String platformId, String idempotencyKey, String requestFingerprint) {
        super(platformId);
        this.idempotencyKey = idempotencyKey;
        this.requestFingerprint = requestFingerprint;
        this.status = ProjectProvisioningStatus.SUBMITTED;
        this.checkpoint = ProjectProvisioningStatus.SUBMITTED.name();
        this.retryable = true;
        this.attempt = 0;
        this.version = 0L;
    }

    public void checkpoint(ProjectProvisioningStatus next, UUID projectId, UUID workspaceId) {
        this.status = next;
        this.checkpoint = next.name();
        this.projectId = projectId;
        this.workspaceId = workspaceId;
        this.attempt++;
    }

    public void bindSession(String sessionId) {
        this.sessionId = sessionId;
        checkpoint(ProjectProvisioningStatus.SESSION_BOUND, projectId, workspaceId);
    }

    public void ready() {
        this.status = ProjectProvisioningStatus.READY;
        this.checkpoint = ProjectProvisioningStatus.READY.name();
        this.errorCode = null;
        this.errorMessage = null;
        this.retryable = false;
    }

    public void fail(String errorCode, String errorMessage, boolean retryable) {
        this.status = ProjectProvisioningStatus.FAILED;
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
        this.retryable = retryable;
    }

    public String getIdempotencyKey() { return idempotencyKey; }
    public String getRequestFingerprint() { return requestFingerprint; }
    public ProjectProvisioningStatus getStatus() { return status; }
    public String getCheckpoint() { return checkpoint; }
    public UUID getProjectId() { return projectId; }
    public UUID getWorkspaceId() { return workspaceId; }
    public String getSessionId() { return sessionId; }
    public String getErrorCode() { return errorCode; }
    public String getErrorMessage() { return errorMessage; }
    public boolean isRetryable() { return retryable; }
    public int getAttempt() { return attempt; }
    public Long getVersion() { return version; }
}
