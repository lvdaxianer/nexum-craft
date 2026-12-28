package com.nexumcraft.platform.project.web;

import java.util.UUID;
import java.util.List;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiResponse;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.project.service.ProjectManagementService;
import com.nexumcraft.platform.project.service.ProjectProvisioningService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 项目管理 REST 接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
@RestController
@Validated
@RequestMapping("/api/v1/projects")
public class ProjectController {
    private final ProjectManagementService service;
    private final ProjectProvisioningService provisioningService;

    public ProjectController(
            ProjectManagementService service,
            ProjectProvisioningService provisioningService) {
        this.service = service;
        this.provisioningService = provisioningService;
    }

    @GetMapping
    public ApiResponse<PageResponse<ProjectCardResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(defaultValue = "1") @Positive int page,
            @RequestParam(defaultValue = "10") @Positive @Max(100) int size,
            @RequestParam(defaultValue = "") String like,
            @RequestParam(defaultValue = "false") boolean archived) {
        return ApiResponse.success(service.list(actor, page, size, like, archived));
    }

    @GetMapping("/summary")
    public ApiResponse<ProjectSummaryResponse> summary(
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.success(service.summary(actor));
    }

    @GetMapping("/options")
    public ApiResponse<List<ProjectOptionResponse>> options(
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.success(service.options(actor));
    }

    @GetMapping("/{id}")
    public ApiResponse<ProjectResponse> get(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id) {
        return ApiResponse.success(service.get(actor, id));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<ProjectResponse>> create(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody ProjectRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(service.create(actor, request)));
    }

    @PostMapping("/provision")
    public ResponseEntity<ApiResponse<ProjectProvisionResponse>> provision(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody ProjectProvisionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(provisioningService.provision(actor, request)));
    }

    /**
     * 归档项目并级联归档工作区。
     *
     * @param actor 当前操作者
     * @param id 项目标识
     * @return 归档后的项目
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     */
    @PostMapping("/{id}/archive")
    public ApiResponse<ProjectResponse> archive(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id) {
        return ApiResponse.success(service.archive(actor, id));
    }

    /**
     * 恢复项目但保留工作区归档状态。
     *
     * @param actor 当前操作者
     * @param id 项目标识
     * @return 恢复后的项目
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     */
    @PostMapping("/{id}/restore")
    public ApiResponse<ProjectResponse> restore(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id) {
        return ApiResponse.success(service.restore(actor, id));
    }

    @GetMapping("/{id}/provisioning")
    public ApiResponse<ProjectProvisionResponse> provisioning(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id) {
        return ApiResponse.success(provisioningService.latest(actor, id));
    }

    @PutMapping("/{id}")
    public ApiResponse<ProjectResponse> update(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @Valid @RequestBody ProjectRequest request) {
        return ApiResponse.success(service.update(actor, id, request));
    }

    /**
     * 部分更新项目名称和描述。
     *
     * @param actor 当前操作者
     * @param id 项目标识
     * @param request 项目资料请求
     * @return 更新后的项目
     * @author lvdaxianer@yeah.net
     * @date 2026-12-13
     */
    @PatchMapping("/{id}/metadata")
    public ApiResponse<ProjectResponse> updateMetadata(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @Valid @RequestBody ProjectMetadataRequest request) {
        return ApiResponse.success(service.updateMetadata(actor, id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id) {
        service.delete(actor, id);
        return ResponseEntity.noContent().build();
    }
}
