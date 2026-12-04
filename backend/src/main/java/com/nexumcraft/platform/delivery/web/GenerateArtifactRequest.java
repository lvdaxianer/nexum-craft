package com.nexumcraft.platform.delivery.web;

import jakarta.validation.constraints.NotBlank;

public record GenerateArtifactRequest(
        @NotBlank String stage,
        @NotBlank String content) {
}
