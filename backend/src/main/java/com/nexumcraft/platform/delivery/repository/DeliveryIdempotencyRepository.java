package com.nexumcraft.platform.delivery.repository;

import java.util.UUID;

import com.nexumcraft.platform.delivery.domain.DeliveryIdempotencyRecord;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryIdempotencyRepository extends JpaRepository<DeliveryIdempotencyRecord, UUID> {
    Optional<DeliveryIdempotencyRecord> findByPlatformIdAndOperationAndIdempotencyKey(
            String platformId, String operation, String idempotencyKey);
}
