package com.nexumcraft.platform.delivery.domain;

import java.util.UUID;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "delivery_rounds")
public class DeliveryRound extends BasePlatformEntity {
    @Column(name = "workspace_id", nullable = false, length = 128)
    private String workspaceId;

    @Column(name = "material_id", nullable = false)
    private UUID materialId;

    @Enumerated(EnumType.STRING)
    @Column(name = "current_stage", nullable = false, length = 32)
    private DeliveryStage currentStage;

    @Column(name = "nexum_session_id", length = 128)
    private String nexumSessionId;

    @Column(name = "nexum_last_sequence", nullable = false)
    private Long nexumLastSequence;

    @Version
    @Column(nullable = false)
    private Long version;

    protected DeliveryRound() {
    }

    public DeliveryRound(String platformId, String workspaceId, UUID materialId) {
        super(platformId);
        this.workspaceId = workspaceId;
        this.materialId = materialId;
        this.currentStage = DeliveryStage.REQUIREMENT;
        this.version = 0L;
        this.nexumLastSequence = 0L;
    }

    public void advanceTo(DeliveryStage stage) {
        this.currentStage = stage;
    }

    public void bindNexumSession(String sessionId) {
        this.nexumSessionId = sessionId;
    }

    public void recordNexumSequence(long sequence) {
        if (sequence < 0) {
            throw new IllegalArgumentException("Nexum sequence must not be negative");
        }
        this.nexumLastSequence = Math.max(this.nexumLastSequence, sequence);
    }

    public String getWorkspaceId() { return workspaceId; }
    public UUID getMaterialId() { return materialId; }
    public DeliveryStage getCurrentStage() { return currentStage; }
    public String getNexumSessionId() { return nexumSessionId; }
    public Long getNexumLastSequence() { return nexumLastSequence; }
    public Long getVersion() { return version; }
}
