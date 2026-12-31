package com.nexumcraft.platform.mcp.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * MCP 审核请求。
 *
 * @param decision 审核决定
 * @param comment 驳回意见
 * @param resourceLockVersion 资源锁版本
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
public record McpReviewRequest(
        @NotNull McpReviewDecision decision,
        String comment,
        @PositiveOrZero long resourceLockVersion) {
}
