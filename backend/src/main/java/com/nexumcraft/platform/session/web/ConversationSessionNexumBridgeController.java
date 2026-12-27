package com.nexumcraft.platform.session.web;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.session.service.ConversationSessionNexumBridgeService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

/** 独立会话范围的同源 Nexum Chat Protocol 与 SSE 代理。 */
@RestController
@RequestMapping("/api/v1/sessions/{sessionId}/nexum")
public class ConversationSessionNexumBridgeController {
    private final ConversationSessionNexumBridgeService bridgeService;

    public ConversationSessionNexumBridgeController(ConversationSessionNexumBridgeService bridgeService) {
        this.bridgeService = bridgeService;
    }

    @RequestMapping({"", "/", "/{*nexumPath}"})
    public StreamingResponseBody proxy(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID sessionId,
            @PathVariable(required = false) String nexumPath,
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {
        return bridgeService.proxy(actor, sessionId, nexumPath, request, response);
    }
}
