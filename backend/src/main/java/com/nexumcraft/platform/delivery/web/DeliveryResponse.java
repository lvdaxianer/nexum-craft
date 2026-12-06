package com.nexumcraft.platform.delivery.web;

import java.util.UUID;

import com.nexumcraft.platform.delivery.domain.DeliveryArtifact;
import com.nexumcraft.platform.delivery.domain.DeliveryExecution;
import com.nexumcraft.platform.delivery.domain.DeliveryMaterial;
import com.nexumcraft.platform.delivery.domain.DeliveryRound;
import java.time.Instant;
import java.util.List;

public record DeliveryResponse(
        Material material,
        Round round,
        List<Artifact> artifacts,
        List<Execution> executions) {
    public static DeliveryResponse from(DeliverySnapshot snapshot) {
        return new DeliveryResponse(
                Material.from(snapshot.material()),
                Round.from(snapshot.round()),
                snapshot.artifacts().stream().map(Artifact::from).toList(),
                snapshot.executions().stream().map(Execution::from).toList());
    }

    public record Material(UUID id, String workspaceId, String title, String content) {
        static Material from(DeliveryMaterial material) {
            return new Material(material.getId(), material.getWorkspaceId(),
                    material.getTitle(), material.getContent());
        }
    }

    public record Round(UUID id, String workspaceId, UUID materialId, String currentStage,
                        String nexumSessionId, Long nexumLastSequence, Long version) {
        static Round from(DeliveryRound round) {
            return new Round(round.getId(), round.getWorkspaceId(), round.getMaterialId(),
                    round.getCurrentStage().value(), round.getNexumSessionId(),
                    round.getNexumLastSequence(), round.getVersion());
        }
    }

    public record Artifact(UUID id, String stage, Long version, UUID previousArtifactId,
                           String status, String content, String reviewComment,
                           UUID reviewedBy, Instant reviewedAt) {
        static Artifact from(DeliveryArtifact artifact) {
            return new Artifact(artifact.getId(), artifact.getStage().value(),
                    artifact.getArtifactVersion(), artifact.getPreviousArtifactId(),
                    artifact.getStatus().name(), artifact.getContent(), artifact.getReviewComment(),
                    artifact.getReviewedBy(), artifact.getReviewedAt());
        }
    }

    public record Execution(UUID id, String kind, String status, String command,
                            Integer exitCode, String summary, String log, String deploymentPath,
                            boolean healthCheckPassed, Instant startedAt, Instant finishedAt) {
        static Execution from(DeliveryExecution execution) {
            return new Execution(execution.getId(), execution.getKind().name(),
                    execution.getStatus().name(), execution.getCommand(), execution.getExitCode(),
                    execution.getSummary(), execution.getLog(), execution.getDeploymentPath(),
                    execution.isHealthCheckPassed(), execution.getStartedAt(), execution.getFinishedAt());
        }
    }
}
