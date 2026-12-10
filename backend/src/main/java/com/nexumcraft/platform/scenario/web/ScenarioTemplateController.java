package com.nexumcraft.platform.scenario.web;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiResponse;
import com.nexumcraft.platform.scenario.service.ScenarioTemplateService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 场景模板 REST 接口。 */
@RestController
@RequestMapping("/api/v1/scenario-templates")
public class ScenarioTemplateController {
    private final ScenarioTemplateService service;

    /** 创建场景模板控制器。 */
    public ScenarioTemplateController(ScenarioTemplateService service) {
        this.service = service;
    }

    /** 查询平台模板。 */
    @GetMapping
    public ApiResponse<List<ScenarioTemplateResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.success(service.list(actor.platformId()));
    }

    /** 查询新建项目模板选项。 */
    @GetMapping("/options")
    public ApiResponse<List<ScenarioTemplateResponse>> options(
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.success(service.listOptions(actor.platformId()));
    }

    /** 创建待审核模板。 */
    @PostMapping
    public ResponseEntity<ApiResponse<ScenarioTemplateResponse>> create(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody ScenarioTemplateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(service.create(actor.platformId(), request)));
    }

    /** 审核模板。 */
    @PostMapping("/{id}/review")
    public ApiResponse<ScenarioTemplateResponse> review(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @Valid @RequestBody ScenarioTemplateReviewRequest request) {
        return ApiResponse.success(service.review(actor.platformId(), id, request, actor.username()));
    }

    /** 发布或下架模板。 */
    @PostMapping("/{id}/publication")
    public ApiResponse<ScenarioTemplateResponse> publication(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @Valid @RequestBody ScenarioTemplatePublicationRequest request) {
        return ApiResponse.success(service.setPublication(actor.platformId(), id,
                request.published(), request.lockVersion()));
    }

    /** 启用或停用模板。 */
    @PostMapping("/{id}/enabled")
    public ApiResponse<ScenarioTemplateResponse> enabled(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @Valid @RequestBody ScenarioTemplatePublicationRequest request) {
        return ApiResponse.success(service.setEnabled(actor.platformId(), id,
                request.published(), request.lockVersion()));
    }
}
