package com.nexumcraft.platform.delivery.service;

import java.util.UUID;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.delivery.domain.DeliveryArtifact;
import com.nexumcraft.platform.delivery.domain.DeliveryArtifactStatus;
import com.nexumcraft.platform.delivery.domain.DeliveryMaterial;
import com.nexumcraft.platform.delivery.domain.DeliveryRound;
import com.nexumcraft.platform.delivery.domain.DeliveryStage;
import com.nexumcraft.platform.delivery.domain.DeliveryWorkflow;
import com.nexumcraft.platform.delivery.repository.DeliveryArtifactRepository;
import com.nexumcraft.platform.delivery.repository.DeliveryExecutionRepository;
import com.nexumcraft.platform.delivery.repository.DeliveryMaterialRepository;
import com.nexumcraft.platform.delivery.repository.DeliveryRoundRepository;
import com.nexumcraft.platform.delivery.web.DeliverySnapshot;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeliveryWorkflowService {
    private final DeliveryMaterialRepository materialRepository;
    private final DeliveryRoundRepository roundRepository;
    private final DeliveryArtifactRepository artifactRepository;
    private final DeliveryExecutionRepository executionRepository;
    private final DeliveryAuditService auditService;
    private final DeliveryIdempotencyService idempotencyService;

    public DeliveryWorkflowService(
            DeliveryMaterialRepository materialRepository,
            DeliveryRoundRepository roundRepository,
            DeliveryArtifactRepository artifactRepository,
            DeliveryExecutionRepository executionRepository,
            DeliveryAuditService auditService,
            DeliveryIdempotencyService idempotencyService) {
        this.materialRepository = materialRepository;
        this.roundRepository = roundRepository;
        this.artifactRepository = artifactRepository;
        this.executionRepository = executionRepository;
        this.auditService = auditService;
        this.idempotencyService = idempotencyService;
    }

    @Transactional
    public DeliverySnapshot createRound(
            AuthenticatedUser actor, String workspaceId, String title, String content) {
        return createRound(actor, workspaceId, title, content, null);
    }

    @Transactional
    public DeliverySnapshot createRound(
            AuthenticatedUser actor, String workspaceId, String title,
            String content, String idempotencyKey) {
        var idempotentRound = idempotencyService.findExisting(actor, "CREATE_ROUND", idempotencyKey,
                workspaceId, title, content);
        if (idempotentRound.isPresent()) {
            return snapshot(actor, idempotentRound.get());
        }
        String platformId = actor.platformId();
        DeliveryMaterial material = materialRepository
                .findByPlatformIdAndWorkspaceId(platformId, workspaceId)
                .map(existing -> {
                    if (!existing.getContent().equals(content) || !existing.getTitle().equals(title)) {
                        throw new DeliveryException(ApiErrorCode.DELIVERY_INVALID_STATE,
                                Map.of("workspaceId", workspaceId));
                    }
                    return existing;
                })
                .orElseGet(() -> materialRepository.save(new DeliveryMaterial(
                        platformId, workspaceId, title.trim(), content)));
        DeliveryRound round = roundRepository.save(new DeliveryRound(
                platformId, workspaceId, material.getId()));
        artifactRepository.save(new DeliveryArtifact(
                platformId, round.getId(), DeliveryStage.REQUIREMENT, 1L, null,
                DeliveryArtifactStatus.APPROVED, content));
        auditService.record(actor, "DELIVERY_ROUND_CREATED", String.valueOf(round.getId()),
                "workspaceId=" + workspaceId + ",materialId=" + material.getId());
        idempotencyService.remember(actor, "CREATE_ROUND", idempotencyKey, round.getId(),
                workspaceId, title, content);
        return snapshot(actor, round.getId());
    }

    @Transactional(readOnly = true)
    public DeliverySnapshot snapshot(AuthenticatedUser actor, UUID roundId) {
        DeliveryRound round = findRound(actor, roundId);
        DeliveryMaterial material = materialRepository.findById(round.getMaterialId())
                .orElseThrow(() -> new DeliveryException(ApiErrorCode.DELIVERY_NOT_FOUND));
        return new DeliverySnapshot(material, round,
                artifactRepository.findByPlatformIdAndRoundIdOrderByStageAscArtifactVersionAsc(
                        actor.platformId(), roundId),
                executionRepository.findByPlatformIdAndRoundIdOrderByCreatedAtAscIdAsc(
                        actor.platformId(), roundId));
    }

    @Transactional(readOnly = true)
    public DeliverySnapshot latestRound(AuthenticatedUser actor, String workspaceId) {
        UUID roundId = roundRepository
                .findTopByPlatformIdAndWorkspaceIdOrderByIdDesc(actor.platformId(), workspaceId)
                .map(DeliveryRound::getId)
                .orElseThrow(() -> new DeliveryException(ApiErrorCode.DELIVERY_NOT_FOUND));
        return snapshot(actor, roundId);
    }

    @Transactional
    public DeliverySnapshot generate(
            AuthenticatedUser actor, UUID roundId, DeliveryStage stage, String content) {
        return generate(actor, roundId, stage, content, null);
    }

    @Transactional
    public DeliverySnapshot generate(
            AuthenticatedUser actor, UUID roundId, DeliveryStage stage,
            String content, String idempotencyKey) {
        var existing = idempotencyService.findExisting(actor, "GENERATE_ARTIFACT", idempotencyKey,
                String.valueOf(roundId), stage.value(), content);
        if (existing.isPresent()) {
            return snapshot(actor, existing.get());
        }
        DeliveryRound round = findRoundForUpdate(actor, roundId);
        DeliveryArtifact latest = artifactRepository
                .findTopByPlatformIdAndRoundIdAndStageOrderByArtifactVersionDesc(
                        actor.platformId(), roundId, stage)
                .orElse(null);
        if (latest != null) {
            if (latest.getStatus() == DeliveryArtifactStatus.REJECTED) {
                DeliveryWorkflow.ensureCanRegenerate(latest.getStatus(), latest.getArtifactVersion());
            } else {
                DeliveryWorkflow.ensureCanGenerate(latest.getStatus());
            }
        }
        if (round.getCurrentStage() != stage) {
            DeliveryWorkflow.ensureStageCanStart(
                    stage, round.getCurrentStage(), latestApprovedPreviousStage(actor, round));
            round.advanceTo(stage);
        }
        long nextVersion = latest == null ? 1L : latest.getArtifactVersion() + 1L;
        artifactRepository.save(new DeliveryArtifact(
                actor.platformId(), roundId, stage, nextVersion,
                latest == null ? null : latest.getId(),
                DeliveryArtifactStatus.PENDING_REVIEW, content));
        auditService.record(actor, "DELIVERY_ARTIFACT_GENERATED", String.valueOf(roundId),
                "stage=" + stage.value() + ",version=" + nextVersion);
        idempotencyService.remember(actor, "GENERATE_ARTIFACT", idempotencyKey, roundId,
                String.valueOf(roundId), stage.value(), content);
        return snapshot(actor, roundId);
    }

    @Transactional
    public DeliverySnapshot review(
            AuthenticatedUser actor, UUID roundId, DeliveryStage stage, Long version,
            boolean approved, String comment) {
        return review(actor, roundId, stage, version, approved, comment, null);
    }

    @Transactional
    public DeliverySnapshot review(
            AuthenticatedUser actor, UUID roundId, DeliveryStage stage, Long version,
            boolean approved, String comment, String idempotencyKey) {
        var existing = idempotencyService.findExisting(actor, "REVIEW_ARTIFACT", idempotencyKey,
                String.valueOf(roundId), stage.value(), String.valueOf(version),
                String.valueOf(approved), comment == null ? "" : comment);
        if (existing.isPresent()) {
            return snapshot(actor, existing.get());
        }
        DeliveryRound round = findRoundForUpdate(actor, roundId);
        DeliveryArtifact artifact = artifactRepository
                .findByPlatformIdAndRoundIdAndStageAndArtifactVersion(
                        actor.platformId(), roundId, stage, version)
                .orElseThrow(() -> new DeliveryException(ApiErrorCode.DELIVERY_NOT_FOUND));
        if (artifact.getStatus() != DeliveryArtifactStatus.PENDING_REVIEW) {
            throw new DeliveryException(ApiErrorCode.DELIVERY_INVALID_STATE);
        }
        artifact.review(actor.id(), approved, comment);
        auditService.record(actor, approved ? "DELIVERY_ARTIFACT_APPROVED" : "DELIVERY_ARTIFACT_REJECTED",
                String.valueOf(roundId), "stage=" + stage.value() + ",version=" + version);
        idempotencyService.remember(actor, "REVIEW_ARTIFACT", idempotencyKey, roundId,
                String.valueOf(roundId), stage.value(), String.valueOf(version),
                String.valueOf(approved), comment == null ? "" : comment);
        return snapshot(actor, roundId);
    }

    @Transactional
    public DeliverySnapshot bindNexumSession(
            AuthenticatedUser actor, UUID roundId, String sessionId) {
        DeliveryRound round = findRoundForUpdate(actor, roundId);
        if (round.getNexumSessionId() != null && !round.getNexumSessionId().equals(sessionId)) {
            throw new DeliveryException(ApiErrorCode.DELIVERY_INVALID_STATE,
                    Map.of("sessionId", "交付轮次已经绑定其他 Nexum 会话"));
        }
        round.bindNexumSession(sessionId.trim());
        auditService.record(actor, "DELIVERY_NEXUM_SESSION_BOUND", String.valueOf(roundId),
                "sessionId=" + sessionId.trim());
        return snapshot(actor, roundId);
    }

    @Transactional
    public void recordNexumSequence(AuthenticatedUser actor, UUID roundId, long sequence) {
        DeliveryRound round = findRoundForUpdate(actor, roundId);
        if (round.getNexumSessionId() == null) {
            throw new DeliveryException(ApiErrorCode.DELIVERY_INVALID_STATE);
        }
        round.recordNexumSequence(sequence);
    }

    private DeliveryArtifactStatus latestApprovedPreviousStage(
            AuthenticatedUser actor, DeliveryRound round) {
        DeliveryStage previous = round.getCurrentStage();
        return artifactRepository
                .findTopByPlatformIdAndRoundIdAndStageOrderByArtifactVersionDesc(
                        actor.platformId(), round.getId(), previous)
                .map(DeliveryArtifact::getStatus)
                .orElse(DeliveryArtifactStatus.NOT_GENERATED);
    }

    private DeliveryRound findRound(AuthenticatedUser actor, UUID roundId) {
        return roundRepository.findByPlatformIdAndId(actor.platformId(), roundId)
                .orElseThrow(() -> new DeliveryException(ApiErrorCode.DELIVERY_NOT_FOUND));
    }

    private DeliveryRound findRoundForUpdate(AuthenticatedUser actor, UUID roundId) {
        return roundRepository.findByPlatformIdAndIdForUpdate(actor.platformId(), roundId)
                .orElseThrow(() -> new DeliveryException(ApiErrorCode.DELIVERY_NOT_FOUND));
    }
}
