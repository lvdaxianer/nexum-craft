package com.nexumcraft.platform.delivery.repository;

import java.util.UUID;

import com.nexumcraft.platform.delivery.domain.DeliveryRound;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;

public interface DeliveryRoundRepository extends JpaRepository<DeliveryRound, UUID> {
    Optional<DeliveryRound> findByPlatformIdAndId(String platformId, UUID id);

    Optional<DeliveryRound> findTopByPlatformIdAndWorkspaceIdOrderByIdDesc(
            String platformId, String workspaceId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select round from DeliveryRound round where round.platformId = :platformId and round.id = :id")
    Optional<DeliveryRound> findByPlatformIdAndIdForUpdate(String platformId, UUID id);
}
