package com.nexumcraft.platform.delivery.repository;

import java.util.UUID;

import com.nexumcraft.platform.delivery.domain.DeliveryMaterial;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryMaterialRepository extends JpaRepository<DeliveryMaterial, UUID> {
    Optional<DeliveryMaterial> findByPlatformIdAndWorkspaceId(String platformId, String workspaceId);
}
