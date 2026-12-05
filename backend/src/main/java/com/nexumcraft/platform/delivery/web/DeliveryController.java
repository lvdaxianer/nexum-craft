package com.nexumcraft.platform.delivery.web;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.delivery.domain.DeliveryStage;
import com.nexumcraft.platform.delivery.service.DeliveryWorkflowService;
import com.nexumcraft.platform.delivery.service.DeliveryExecutionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/v1")
public class DeliveryController {
    private final DeliveryWorkflowService service;
    private final DeliveryExecutionService executionService;

    public DeliveryController(DeliveryWorkflowService service, DeliveryExecutionService executionService) {
        this.service = service;
        this.executionService = executionService;
    }

    @PostMapping("/workspaces/{workspaceId}/deliveries")
    public ResponseEntity<DeliveryResponse> create(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String workspaceId,
            @Valid @RequestBody CreateDeliveryRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return ResponseEntity.status(HttpStatus.CREATED).body(DeliveryResponse.from(
                hasKey(idempotencyKey)
                        ? service.createRound(actor, workspaceId, request.title(), request.content(), idempotencyKey)
                        : service.createRound(actor, workspaceId, request.title(), request.content())));
    }

    @GetMapping("/deliveries/{roundId}")
    public DeliveryResponse snapshot(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long roundId) {
        return DeliveryResponse.from(service.snapshot(actor, roundId));
    }

    @GetMapping("/workspaces/{workspaceId}/deliveries/latest")
    public DeliveryResponse latest(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String workspaceId) {
        return DeliveryResponse.from(service.latestRound(actor, workspaceId));
    }

    @PostMapping("/deliveries/{roundId}/artifacts")
    public DeliveryResponse generate(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long roundId,
            @Valid @RequestBody GenerateArtifactRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        DeliveryStage targetStage = DeliveryStage.fromValue(request.stage());
        return DeliveryResponse.from(hasKey(idempotencyKey)
                ? service.generate(actor, roundId, targetStage, request.content(), idempotencyKey)
                : service.generate(actor, roundId, targetStage, request.content()));
    }

    @PostMapping("/deliveries/{roundId}/artifacts/{stage}/review")
    public DeliveryResponse review(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long roundId,
            @PathVariable String stage,
            @Valid @RequestBody ReviewArtifactRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        DeliveryStage targetStage = DeliveryStage.fromValue(stage);
        return DeliveryResponse.from(hasKey(idempotencyKey)
                ? service.review(actor, roundId, targetStage, request.version(),
                        request.approved(), request.comment(), idempotencyKey)
                : service.review(actor, roundId, targetStage, request.version(),
                        request.approved(), request.comment()));
    }

    private boolean hasKey(String idempotencyKey) {
        return idempotencyKey != null && !idempotencyKey.isBlank();
    }

    @PostMapping("/deliveries/{roundId}/testing/run")
    public DeliveryResponse runTests(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long roundId) {
        return DeliveryResponse.from(executionService.runTests(actor, roundId));
    }

    @PostMapping("/deliveries/{roundId}/nexum-session")
    public DeliveryResponse bindNexumSession(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long roundId,
            @Valid @RequestBody BindNexumSessionRequest request) {
        return DeliveryResponse.from(service.bindNexumSession(actor, roundId, request.sessionId()));
    }

    @PostMapping("/deliveries/{roundId}/deployment/run")
    public DeliveryResponse deploy(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long roundId) {
        return DeliveryResponse.from(executionService.deploy(actor, roundId));
    }
}
