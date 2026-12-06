package com.nexumcraft.platform.delivery.web;

import java.util.UUID;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.delivery.service.DeliveryNexumBridgeService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 同源暴露 round-scoped Chat Protocol，并把业务授权留在 Spring。 */
@RestController
@RequestMapping("/api/v1/deliveries/{roundId}/nexum")
public class DeliveryNexumBridgeController {
    private final DeliveryNexumBridgeService bridgeService;

    public DeliveryNexumBridgeController(DeliveryNexumBridgeService bridgeService) {
        this.bridgeService = bridgeService;
    }

    @RequestMapping({"", "/", "/{*nexumPath}"})
    public void proxy(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID roundId,
            @PathVariable(required = false) String nexumPath,
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {
        bridgeService.proxy(actor, roundId, nexumPath, request, response);
    }
}
