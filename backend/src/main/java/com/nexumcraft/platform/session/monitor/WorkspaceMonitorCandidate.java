package com.nexumcraft.platform.session.monitor;

import java.time.Instant;
import java.util.UUID;

/**
 * 工作区会话候选查询投影记录。
 *
 * @param workspaceId 工作区标识
 * @param projectId 项目标识
 * @param title 工作区显示标题
 * @param runtimeSessionId Runtime 会话标识
 * @param updatedAt 最近绑定活动时间
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
public record WorkspaceMonitorCandidate(
        UUID workspaceId, UUID projectId, String title, String runtimeSessionId, Instant updatedAt) {
}
