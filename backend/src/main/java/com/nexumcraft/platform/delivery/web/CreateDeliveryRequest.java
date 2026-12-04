package com.nexumcraft.platform.delivery.web;

import jakarta.validation.constraints.NotBlank;

public record CreateDeliveryRequest(
        @NotBlank String title,
        @NotBlank String content) {
}
