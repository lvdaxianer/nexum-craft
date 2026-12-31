package com.nexumcraft.platform.mcp.web;

import com.nexumcraft.platform.common.api.ApiResponse;
import com.nexumcraft.platform.mcp.service.McpRuntimeServiceAuthenticator;
import com.nexumcraft.platform.mcp.service.McpManagementService;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.RequestHeader;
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
@RequestMapping("/api/internal/nexum/mcps")
public class McpRuntimeConfigController {
    private final McpManagementService service;
    private final McpRuntimeServiceAuthenticator authenticator;

    /**
     * 创建 Runtime MCP 配置控制器。
     *
     * @param service MCP 管理服务
     * @param authenticator Runtime 内部服务鉴权器
     */
    public McpRuntimeConfigController(
            McpManagementService service, McpRuntimeServiceAuthenticator authenticator) {
        this.service = service;
        this.authenticator = authenticator;
    }

    /**
     * 读取当前平台审核通过且启用的 MCP 集合。
     *
     * @param authorization Runtime 服务令牌
     * @param platformId Runtime 声明的平台范围
     * @return 全局 MCP active-config
     */
    @GetMapping("/active")
    public ApiResponse<McpActiveConfigResponse> active(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false)
            String authorization,
            @RequestHeader(value = "X-Nexum-Platform-Id", required = false)
            String platformId) {
        String authenticatedPlatformId = authenticator.authenticate(authorization, platformId);
        return ApiResponse.success(service.activeConfig(authenticatedPlatformId));
    }
}
