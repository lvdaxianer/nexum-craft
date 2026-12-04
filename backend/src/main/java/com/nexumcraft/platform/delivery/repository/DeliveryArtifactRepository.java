package com.nexumcraft.platform.delivery.repository;

import com.nexumcraft.platform.delivery.domain.DeliveryArtifact;
import com.nexumcraft.platform.delivery.domain.DeliveryArtifactStatus;
import com.nexumcraft.platform.delivery.domain.DeliveryStage;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryArtifactRepository extends JpaRepository<DeliveryArtifact, Long> {
    List<DeliveryArtifact> findByPlatformIdAndRoundIdOrderByStageAscArtifactVersionAsc(
            String platformId, Long roundId);

    Optional<DeliveryArtifact> findTopByPlatformIdAndRoundIdAndStageOrderByArtifactVersionDesc(
            String platformId, Long roundId, DeliveryStage stage);

    Optional<DeliveryArtifact> findByPlatformIdAndRoundIdAndStageAndArtifactVersion(
            String platformId, Long roundId, DeliveryStage stage, Long artifactVersion);

    boolean existsByPlatformIdAndRoundIdAndStageAndStatus(
            String platformId, Long roundId, DeliveryStage stage, DeliveryArtifactStatus status);
}
