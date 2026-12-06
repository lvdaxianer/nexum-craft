package com.nexumcraft.platform.delivery.domain;

import java.util.UUID;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "delivery_executions")
public class DeliveryExecution extends BasePlatformEntity {
    @Column(name = "round_id", nullable = false)
    private UUID roundId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private DeliveryExecutionKind kind;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private DeliveryExecutionStatus status;

    @Column(nullable = false, length = 500)
    private String command;

    @Column(name = "exit_code")
    private Integer exitCode;

    @Column(length = 2000)
    private String summary;

    @Column(columnDefinition = "TEXT")
    private String log;

    @Column(name = "deployment_path", length = 500)
    private String deploymentPath;

    @Column(name = "health_check_passed", nullable = false)
    private boolean healthCheckPassed;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    protected DeliveryExecution() {
    }

    public DeliveryExecution(String platformId, UUID roundId, DeliveryExecutionKind kind, String command) {
        super(platformId);
        this.roundId = roundId;
        this.kind = kind;
        this.command = command;
        this.status = DeliveryExecutionStatus.PENDING;
    }

    public void start() {
        status = DeliveryExecutionStatus.RUNNING;
        startedAt = Instant.now();
    }

    public void finish(
            DeliveryExecutionStatus status,
            int exitCode,
            String summary,
            String log,
            String deploymentPath,
            boolean healthCheckPassed) {
        this.status = status;
        this.exitCode = exitCode;
        this.summary = summary;
        this.log = log;
        this.deploymentPath = deploymentPath;
        this.healthCheckPassed = healthCheckPassed;
        this.finishedAt = Instant.now();
    }

    public UUID getRoundId() { return roundId; }
    public DeliveryExecutionKind getKind() { return kind; }
    public DeliveryExecutionStatus getStatus() { return status; }
    public String getCommand() { return command; }
    public Integer getExitCode() { return exitCode; }
    public String getSummary() { return summary; }
    public String getLog() { return log; }
    public String getDeploymentPath() { return deploymentPath; }
    public boolean isHealthCheckPassed() { return healthCheckPassed; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getFinishedAt() { return finishedAt; }
}
