package com.nexumcraft.platform.delivery.repository;

import java.util.UUID;

import com.nexumcraft.platform.delivery.domain.DeliveryExecution;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryExecutionRepository extends JpaRepository<DeliveryExecution, UUID> {
    List<DeliveryExecution> findByPlatformIdAndRoundIdOrderByCreatedAtAscIdAsc(
            String platformId, UUID roundId);
}
