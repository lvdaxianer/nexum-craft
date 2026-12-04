package com.nexumcraft.platform.delivery.web;

import jakarta.validation.constraints.NotBlank;

public record BindNexumSessionRequest(@NotBlank String sessionId) {
}
