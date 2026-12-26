package com.nexumcraft.platform.session.web;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiResponse;
import com.nexumcraft.platform.session.monitor.SessionMonitorConstants;
import com.nexumcraft.platform.session.monitor.SessionMonitorService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 并行会话监控聚合只读 REST 接口（统一请求审计日志由 RequestAuditFilter 输出）。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
@RestController
@Validated
@RequestMapping("/api/v1/session-monitors")
public class SessionMonitorController {
    private final SessionMonitorService service;

    /**
     * 注入会话监控聚合服务。
     *
     * @param service 会话监控聚合服务
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public SessionMonitorController(SessionMonitorService service) {
        this.service = service;
    }

    /**
     * 查询当前主体可访问的两来源会话监控列表（每页最多 10 条）。
     *
     * @param actor 当前已认证主体
     * @param page 页码（0 起始，最小 0）
     * @param size 每页条数（1 到 10）
     * @param recentKeys 可选最近目标键列表（最多 10 个，支持逗号分隔）
     * @return 统一包裹的监控分页响应（含 recentItems）
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @GetMapping
    public ApiResponse<SessionMonitorPageResponse> list(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(value = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(value = "size", defaultValue = "10") @Min(1) @Max(SessionMonitorConstants.MAX_SIZE) int size,
            @RequestParam(value = "recentKeys", required = false)
            @Size(max = SessionMonitorConstants.RECENT_KEYS_MAX) List<String> recentKeys) {
        // 未提供有效 recentKeys 参数时沿用三参数接口，保持既有调用方行为完全一致
        if (recentKeys == null || recentKeys.isEmpty()) {
            return ApiResponse.success(service.list(actor, page, size));
        }
        return ApiResponse.success(service.list(actor, page, size, recentKeys));
    }
}
