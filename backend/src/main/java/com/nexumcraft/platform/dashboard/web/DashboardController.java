package com.nexumcraft.platform.dashboard.web;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiResponse;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.dashboard.service.DashboardQueryService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 工作台真实聚合 REST 接口。 */
@RestController
@Validated
@RequestMapping("/api/v1/dashboard")
public class DashboardController {
    private final DashboardQueryService service;

    public DashboardController(DashboardQueryService service) {
        this.service = service;
    }

    @GetMapping("/stats")
    public ApiResponse<DashboardStatsResponse> stats(@AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.success(service.stats(actor));
    }

    @GetMapping("/projects")
    public ApiResponse<PageResponse<DashboardProjectResponse>> projects(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "3") @Min(1) @Max(100) int pageSize) {
        return ApiResponse.success(service.projects(actor, page, pageSize));
    }

    @GetMapping("/activities")
    public ApiResponse<PageResponse<DashboardActivityResponse>> activities(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "3") @Min(1) @Max(100) int pageSize) {
        return ApiResponse.success(service.activities(actor, page, pageSize));
    }
}
