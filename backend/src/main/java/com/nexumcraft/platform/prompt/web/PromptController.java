package com.nexumcraft.platform.prompt.web;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiResponse;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.prompt.service.PromptAuditService;
import com.nexumcraft.platform.prompt.service.PromptResourceService;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.validation.annotation.Validated;

/** Prompt 广场 REST 接口。 */
@RestController
@Validated
@RequestMapping("/api/v1/prompts")
public class PromptController {
    private final PromptResourceService service;
    private final PromptAuditService auditService;

    /** 创建 Prompt 控制器。 */
    public PromptController(PromptResourceService service, PromptAuditService auditService) {
        this.service = service;
        this.auditService = auditService;
    }

    /** 分页查询 Prompt。 */
    @GetMapping
    public ApiResponse<PageResponse<PromptCardResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(required = false) SkillReviewStatus reviewStatus,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize) {
        return ApiResponse.success(service.list(actor.platformId(), reviewStatus, keyword, page, pageSize));
    }

    /** 查询新建项目可用 Prompt。 */
    @GetMapping("/options")
    public ApiResponse<List<PromptResponse>> options(
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.success(service.listOptions(actor.platformId()));
    }

    /** 分页查询 Prompt 版本历史。 */
    @GetMapping("/{id}/versions")
    public ApiResponse<PageResponse<PromptVersionSummaryResponse>> versions(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize) {
        return ApiResponse.success(service.listVersions(actor.platformId(), id, page, pageSize));
    }

    /** 查询指定 Prompt 版本的只读详情。 */
    @GetMapping("/{id}/versions/{version}")
    public ApiResponse<PromptVersionDetailResponse> version(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @PathVariable @Min(1) int version) {
        return ApiResponse.success(service.getVersion(actor.platformId(), id, version));
    }

    /** 创建待审核 Prompt。 */
    @PostMapping
    public ResponseEntity<ApiResponse<PromptResponse>> create(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody PromptRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(service.create(actor.platformId(), request)));
    }

    /** 更新 Prompt 草稿。 */
    @PutMapping("/{id}")
    public ApiResponse<PromptResponse> update(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @Valid @RequestBody PromptRequest request) {
        return ApiResponse.success(service.update(actor.platformId(), id, request));
    }

    /** 审核 Prompt。 */
    @PostMapping("/{id}/review")
    public ApiResponse<PromptResponse> review(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @Valid @RequestBody PromptReviewRequest request) {
        return ApiResponse.success(service.review(actor.platformId(), id, request, actor.username()));
    }

    /** 启用或停用 Prompt。 */
    @PostMapping("/{id}/enabled")
    public ApiResponse<PromptResponse> enabled(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @RequestBody @Valid PromptPublicationRequest request) {
        return ApiResponse.success(service.setEnabled(actor.platformId(), id,
                request.published(), request.lockVersion()));
    }

    /** 公开发布或下架 Prompt。 */
    @PostMapping("/{id}/publication")
    public ApiResponse<PromptResponse> publication(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @RequestBody @Valid PromptPublicationRequest request) {
        return ApiResponse.success(service.setPublication(actor.platformId(), id,
                request.published(), request.lockVersion()));
    }

    /** 删除已停用且已下架的 Prompt。 */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @RequestParam @PositiveOrZero long lockVersion) {
        service.delete(actor.platformId(), id, lockVersion);
        auditService.record(actor, "PROMPT_DELETED", id, "lockVersion=" + lockVersion);
        return ResponseEntity.noContent().build();
    }
}
