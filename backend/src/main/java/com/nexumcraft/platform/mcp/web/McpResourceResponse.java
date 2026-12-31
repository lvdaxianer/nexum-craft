package com.nexumcraft.platform.mcp.web;

import com.nexumcraft.platform.mcp.domain.McpReviewStatus;
import com.nexumcraft.platform.mcp.domain.McpTransportType;
import java.time.Instant;
import java.util.UUID;

/**
 * MCP 管理列表和变更响应，只暴露安全摘要。
 *
 * @param id 资源标识
 * @param name 资源名称
 * @param description 资源描述
 * @param transport 传输类型
 * @param status 生命周期状态
 * @param currentVersion 当前版本
 * @param resourceLockVersion 资源锁版本
 * @param enabled 是否启用
 * @param reviewComment 审核意见
 * @param createdAt 创建时间
 * @param updatedAt 更新时间
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
public record McpResourceResponse(
        UUID id,
        String name,
        String description,
        McpTransportType transport,
        McpReviewStatus status,
        long currentVersion,
        long resourceLockVersion,
        boolean enabled,
        String reviewComment,
        Instant createdAt,
        Instant updatedAt) {
}
