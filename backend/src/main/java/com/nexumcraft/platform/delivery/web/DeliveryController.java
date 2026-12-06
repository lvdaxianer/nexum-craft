package com.nexumcraft.platform.delivery.web;

import java.util.UUID;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiResponse;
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
    public ResponseEntity<ApiResponse<DeliveryResponse>> create(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String workspaceId,
            @Valid @RequestBody CreateDeliveryRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(DeliveryResponse.from(
                hasKey(idempotencyKey)
                        ? service.createRound(actor, workspaceId, request.title(), request.content(), idempotencyKey)
                        : service.createRound(actor, workspaceId, request.title(), request.content()))));
    }

    @GetMapping("/deliveries/{roundId}")
    public ApiResponse<DeliveryResponse> snapshot(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID roundId) {
        return ApiResponse.success(DeliveryResponse.from(service.snapshot(actor, roundId)));
    }

    @GetMapping("/workspaces/{workspaceId}/deliveries/latest")
    public ApiResponse<DeliveryResponse> latest(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable String workspaceId) {
        return ApiResponse.success(DeliveryResponse.from(service.latestRound(actor, workspaceId)));
    }

    @PostMapping("/deliveries/{roundId}/artifacts")
    public ApiResponse<DeliveryResponse> generate(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID roundId,
            @Valid @RequestBody GenerateArtifactRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        DeliveryStage targetStage = DeliveryStage.fromValue(request.stage());
        return ApiResponse.success(DeliveryResponse.from(hasKey(idempotencyKey)
                ? service.generate(actor, roundId, targetStage, request.content(), idempotencyKey)
                : service.generate(actor, roundId, targetStage, request.content())));
    }

    @PostMapping("/deliveries/{roundId}/artifacts/{stage}/review")
    public ApiResponse<DeliveryResponse> review(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID roundId,
            @PathVariable String stage,
            @Valid @RequestBody ReviewArtifactRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        DeliveryStage targetStage = DeliveryStage.fromValue(stage);
        return ApiResponse.success(DeliveryResponse.from(hasKey(idempotencyKey)
                ? service.review(actor, roundId, targetStage, request.version(),
                        request.approved(), request.comment(), idempotencyKey)
                : service.review(actor, roundId, targetStage, request.version(),
                        request.approved(), request.comment())));
    }

    private boolean hasKey(String idempotencyKey) {
        return idempotencyKey != null && !idempotencyKey.isBlank();
    }

    @PostMapping("/deliveries/{roundId}/testing/run")
    public ApiResponse<DeliveryResponse> runTests(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID roundId) {
        return ApiResponse.success(DeliveryResponse.from(executionService.runTests(actor, roundId)));
    }

    @PostMapping("/deliveries/{roundId}/nexum-session")
    public ApiResponse<DeliveryResponse> bindNexumSession(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID roundId,
            @Valid @RequestBody BindNexumSessionRequest request) {
        return ApiResponse.success(DeliveryResponse.from(
                service.bindNexumSession(actor, roundId, request.sessionId())));
    }

    @PostMapping("/deliveries/{roundId}/deployment/run")
    public ApiResponse<DeliveryResponse> deploy(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID roundId) {
        return ApiResponse.success(DeliveryResponse.from(executionService.deploy(actor, roundId)));
    }
}
