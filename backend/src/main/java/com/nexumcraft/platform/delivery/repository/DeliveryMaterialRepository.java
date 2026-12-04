package com.nexumcraft.platform.delivery.repository;

import com.nexumcraft.platform.delivery.domain.DeliveryMaterial;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryMaterialRepository extends JpaRepository<DeliveryMaterial, Long> {
    Optional<DeliveryMaterial> findByPlatformIdAndWorkspaceId(String platformId, String workspaceId);
}
