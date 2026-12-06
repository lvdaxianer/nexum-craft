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
@Table(name = "delivery_artifacts")
public class DeliveryArtifact extends BasePlatformEntity {
    @Column(name = "round_id", nullable = false)
    private UUID roundId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private DeliveryStage stage;

    @Column(name = "version", nullable = false)
    private Long artifactVersion;

    @Column(name = "previous_artifact_id")
    private UUID previousArtifactId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private DeliveryArtifactStatus status;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "review_comment", length = 1000)
    private String reviewComment;

    @Column(name = "reviewed_by")
    private UUID reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    protected DeliveryArtifact() {
    }

    public DeliveryArtifact(
            String platformId,
            UUID roundId,
            DeliveryStage stage,
            Long artifactVersion,
            UUID previousArtifactId,
            DeliveryArtifactStatus status,
            String content) {
        super(platformId);
        this.roundId = roundId;
        this.stage = stage;
        this.artifactVersion = artifactVersion;
        this.previousArtifactId = previousArtifactId;
        this.status = status;
        this.content = content;
    }

    public void review(UUID reviewerId, boolean approved, String comment) {
        this.status = approved ? DeliveryArtifactStatus.APPROVED : DeliveryArtifactStatus.REJECTED;
        this.reviewedBy = reviewerId;
        this.reviewComment = comment;
        this.reviewedAt = Instant.now();
    }

    public UUID getRoundId() { return roundId; }
    public DeliveryStage getStage() { return stage; }
    public Long getArtifactVersion() { return artifactVersion; }
    public UUID getPreviousArtifactId() { return previousArtifactId; }
    public DeliveryArtifactStatus getStatus() { return status; }
    public String getContent() { return content; }
    public String getReviewComment() { return reviewComment; }
    public UUID getReviewedBy() { return reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }
}
