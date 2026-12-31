package com.nexumcraft.platform.mcp.web;

import java.util.List;

/**
 * Runtime 平台级 MCP 有效配置响应。
 *
 * @param platformId 平台范围
 * @param revision 平台配置修订号
 * @param servers 当前有效 MCP 集合
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
public record McpActiveConfigResponse(
        String platformId,
        long revision,
        List<McpActiveServerResponse> servers) {
    /**
     * 规范化响应集合。
     */
    public McpActiveConfigResponse {
        servers = servers == null ? List.of() : List.copyOf(servers);
    }
}
