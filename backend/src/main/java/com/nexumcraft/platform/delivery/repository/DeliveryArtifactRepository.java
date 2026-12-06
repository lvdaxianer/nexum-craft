package com.nexumcraft.platform.delivery.repository;

import java.util.UUID;

import com.nexumcraft.platform.delivery.domain.DeliveryArtifact;
import com.nexumcraft.platform.delivery.domain.DeliveryArtifactStatus;
import com.nexumcraft.platform.delivery.domain.DeliveryStage;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryArtifactRepository extends JpaRepository<DeliveryArtifact, UUID> {
    List<DeliveryArtifact> findByPlatformIdAndRoundIdOrderByStageAscArtifactVersionAsc(
            String platformId, UUID roundId);

    Optional<DeliveryArtifact> findTopByPlatformIdAndRoundIdAndStageOrderByArtifactVersionDesc(
            String platformId, UUID roundId, DeliveryStage stage);

    Optional<DeliveryArtifact> findByPlatformIdAndRoundIdAndStageAndArtifactVersion(
            String platformId, UUID roundId, DeliveryStage stage, Long artifactVersion);

    boolean existsByPlatformIdAndRoundIdAndStageAndStatus(
            String platformId, UUID roundId, DeliveryStage stage, DeliveryArtifactStatus status);
}
