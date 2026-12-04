package com.nexumcraft.platform.delivery.repository;

import com.nexumcraft.platform.delivery.domain.DeliveryExecution;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryExecutionRepository extends JpaRepository<DeliveryExecution, Long> {
    List<DeliveryExecution> findByPlatformIdAndRoundIdOrderByCreatedAtAscIdAsc(
            String platformId, Long roundId);
}
