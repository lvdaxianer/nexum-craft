package com.nexumcraft.platform.delivery.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ReviewArtifactRequest(
        @NotNull @Positive Long version,
        @NotNull Boolean approved,
        String comment) {
}
