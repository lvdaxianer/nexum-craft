package com.nexumcraft.platform.session.web;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiResponse;
import com.nexumcraft.platform.session.domain.ConversationSessionStatus;
import com.nexumcraft.platform.session.service.ConversationSessionService;
import com.nexumcraft.platform.session.service.PersonalSkillSessionSyncService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 快速会话元数据 REST 接口。 */
@RestController
@Validated
@RequestMapping("/api/v1/sessions")
public class ConversationSessionController {
    private final ConversationSessionService service;
    private final PersonalSkillSessionSyncService personalSkillSyncService;

    public ConversationSessionController(
            ConversationSessionService service, PersonalSkillSessionSyncService personalSkillSyncService) {
        this.service = service;
        this.personalSkillSyncService = personalSkillSyncService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ConversationSessionResponse>> create(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody(required = false) ConversationSessionCreateRequest request) {
        ConversationSessionCreateRequest effective = request == null
                ? new ConversationSessionCreateRequest(null, null, null) : request;
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(service.create(actor, effective, idempotencyKey)));
    }

    @GetMapping
    public ApiResponse<ConversationSessionPageResponse> list(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(value = "q", required = false) String query,
            @RequestParam(value = "tagId", required = false) UUID tagId,
            @RequestParam(value = "status", required = false) ConversationSessionStatus status,
            @RequestParam(value = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(value = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(value = "sort", defaultValue = "updatedAt") String sort,
            @RequestParam(value = "direction", defaultValue = "desc") String direction) {
        return ApiResponse.success(service.list(
                actor, query, tagId, status, page, size, sort, direction));
    }

    @GetMapping("/{id}")
    public ApiResponse<ConversationSessionResponse> get(
            @AuthenticationPrincipal AuthenticatedUser actor, @PathVariable UUID id) {
        return ApiResponse.success(service.get(actor, id));
    }

    @PatchMapping("/{id}")
    public ApiResponse<ConversationSessionResponse> rename(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @Valid @RequestBody ConversationSessionUpdateRequest request) {
        return ApiResponse.success(service.rename(actor, id, request));
    }

    @PostMapping("/{id}/archive")
    public ApiResponse<ConversationSessionResponse> archive(
            @AuthenticationPrincipal AuthenticatedUser actor, @PathVariable UUID id) {
        return ApiResponse.success(service.archive(actor, id));
    }

    /**
     * 批量归档当前操作者范围内的活动会话。
     *
     * @param actor 当前操作者
     * @param request 批量会话标识请求
     * @return 批量归档结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-31
     */
    @PostMapping("/batch/archive")
    public ApiResponse<BatchSessionActionResponse> batchArchive(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody ConversationSessionBatchRequest request) {
        return ApiResponse.success(service.batchArchive(actor, request));
    }

    @PostMapping("/{id}/restore")
    public ApiResponse<ConversationSessionResponse> restore(
            @AuthenticationPrincipal AuthenticatedUser actor, @PathVariable UUID id) {
        return ApiResponse.success(service.restore(actor, id));
    }

    /** 将当前用户个人 Skill 集合同步到会话 Runtime。 */
    @PostMapping("/{id}/personal-skills/sync")
    public ApiResponse<PersonalSkillSyncResponse> syncPersonalSkills(
            @AuthenticationPrincipal AuthenticatedUser actor, @PathVariable UUID id) {
        return ApiResponse.success(personalSkillSyncService.sync(actor, id));
    }

    /**
     * 永久删除一个已归档会话及其受控工作区。
     *
     * @param actor 当前操作者
     * @param id 会话标识
     * @return 无内容成功响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-18
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser actor, @PathVariable UUID id) {
        service.delete(actor, id);
        return ResponseEntity.noContent().build();
    }

    /**
     * 批量永久删除当前操作者范围内的归档会话。
     *
     * @param actor 当前操作者
     * @param request 批量会话标识请求
     * @return 批量删除结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-31
     */
    @PostMapping("/batch/delete")
    public ApiResponse<BatchSessionActionResponse> batchDelete(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody ConversationSessionBatchRequest request) {
        return ApiResponse.success(service.batchDelete(actor, request));
    }

    @PostMapping("/{id}/fork")
    public ResponseEntity<ApiResponse<ConversationSessionResponse>> fork(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @RequestHeader("Idempotency-Key") String idempotencyKey) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(service.fork(actor, id, idempotencyKey)));
    }
}
