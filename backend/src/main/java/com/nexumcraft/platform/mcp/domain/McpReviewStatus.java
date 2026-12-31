package com.nexumcraft.platform.mcp.domain;

/**
 * MCP 逻辑资源生命周期状态。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
public enum McpReviewStatus {
    /** 等待审核。 */
    PENDING,
    /** 已审核并允许启用。 */
    APPROVED,
    /** 审核拒绝。 */
    REJECTED,
    /** 已审核但被管理员停用。 */
    DISABLED
}
