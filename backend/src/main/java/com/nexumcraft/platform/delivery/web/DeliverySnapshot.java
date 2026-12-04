package com.nexumcraft.platform.delivery.web;

import com.nexumcraft.platform.delivery.domain.DeliveryArtifact;
import com.nexumcraft.platform.delivery.domain.DeliveryExecution;
import com.nexumcraft.platform.delivery.domain.DeliveryMaterial;
import com.nexumcraft.platform.delivery.domain.DeliveryRound;
import java.util.List;

public record DeliverySnapshot(
        DeliveryMaterial material,
        DeliveryRound round,
        List<DeliveryArtifact> artifacts,
        List<DeliveryExecution> executions) {
    public DeliverySnapshot {
        artifacts = List.copyOf(artifacts);
        executions = List.copyOf(executions);
    }
}
