package com.nexumcraft.platform.session.web;

import java.util.UUID;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.session.service.SessionNexumBridgeService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 工作区范围的同源 Nexum Chat Protocol 代理。 */
@RestController
@RequestMapping("/api/v1/workspaces/{workspaceId}/session/nexum")
public class SessionNexumBridgeController {
    private final SessionNexumBridgeService bridgeService;

    public SessionNexumBridgeController(SessionNexumBridgeService bridgeService) {
        this.bridgeService = bridgeService;
    }

    @RequestMapping({"", "/", "/{*nexumPath}"})
    public void proxy(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID workspaceId,
            @PathVariable(required = false) String nexumPath,
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {
        bridgeService.proxy(actor, workspaceId, nexumPath, request, response);
    }
}
