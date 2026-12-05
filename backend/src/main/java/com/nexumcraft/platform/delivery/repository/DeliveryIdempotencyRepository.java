package com.nexumcraft.platform.delivery.repository;

import com.nexumcraft.platform.delivery.domain.DeliveryIdempotencyRecord;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryIdempotencyRepository extends JpaRepository<DeliveryIdempotencyRecord, Long> {
    Optional<DeliveryIdempotencyRecord> findByPlatformIdAndOperationAndIdempotencyKey(
            String platformId, String operation, String idempotencyKey);
}
