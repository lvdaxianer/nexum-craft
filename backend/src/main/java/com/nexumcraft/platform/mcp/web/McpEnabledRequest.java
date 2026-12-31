package com.nexumcraft.platform.mcp.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * MCP 启停请求。
 *
 * @param enabled 是否启用
 * @param resourceLockVersion 资源锁版本
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
public record McpEnabledRequest(
        @NotNull Boolean enabled,
        @PositiveOrZero long resourceLockVersion) {
}
