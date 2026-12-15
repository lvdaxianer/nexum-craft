package com.nexumcraft.platform.session.web;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiResponse;
import com.nexumcraft.platform.session.service.ConversationTagService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 快速会话标签及会话标签绑定 REST 接口。 */
@RestController
@Validated
@RequestMapping("/api/v1/session-tags")
public class ConversationTagController {
    private final ConversationTagService service;

    public ConversationTagController(ConversationTagService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<List<ConversationTagResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.success(service.list(actor));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ConversationTagResponse>> create(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody ConversationTagRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(service.create(actor, request)));
    }

    @PatchMapping("/{id}")
    public ApiResponse<ConversationTagResponse> rename(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @Valid @RequestBody ConversationTagRequest request) {
        return ApiResponse.success(service.rename(actor, id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser actor, @PathVariable UUID id) {
        service.delete(actor, id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/sessions/{sessionId}/tags/{tagId}")
    public ResponseEntity<Void> addToSession(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID sessionId,
            @PathVariable UUID tagId) {
        service.addToSession(actor, sessionId, tagId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/sessions/{sessionId}/tags/{tagId}")
    public ResponseEntity<Void> removeFromSession(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID sessionId,
            @PathVariable UUID tagId) {
        service.removeFromSession(actor, sessionId, tagId);
        return ResponseEntity.noContent().build();
    }
}
