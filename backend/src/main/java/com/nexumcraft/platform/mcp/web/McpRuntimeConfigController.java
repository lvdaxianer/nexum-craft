package com.nexumcraft.platform.mcp.web;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiResponse;
import com.nexumcraft.platform.mcp.service.McpManagementService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台 Runtime 使用的全局 MCP 配置接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
@RestController
@RequestMapping("/api/v1/runtime/mcps")
public class McpRuntimeConfigController {
    private final McpManagementService service;

    /**
     * 创建 Runtime MCP 配置控制器。
     *
     * @param service MCP 管理服务
     */
    public McpRuntimeConfigController(McpManagementService service) {
        this.service = service;
    }

    /**
     * 读取当前平台审核通过且启用的 MCP 集合。
     *
     * @param actor Runtime 平台主体
     * @return 全局 MCP active-config
     */
    @GetMapping("/active")
    public ApiResponse<McpActiveConfigResponse> active(
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.success(service.activeConfig(actor));
    }
}
