package com.nexumcraft.platform.session.web;

import com.nexumcraft.platform.session.monitor.SessionMonitorKind;
import com.nexumcraft.platform.session.monitor.SessionMonitorStatus;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * 会话监控单项对外响应 DTO（不暴露 Runtime 会话 ID、令牌或内部路径）。
 *
 * @param key 稳定监控键
 * @param kind 来源类型（WORKSPACE 或 QUICK）
 * @param projectId 项目标识（仅 WORKSPACE 非空）
 * @param workspaceId 工作区标识（仅 WORKSPACE 非空）
 * @param conversationSessionId 快速会话平台标识（仅 QUICK 非空）
 * @param title 会话显示标题
 * @param status 监控展示状态
 * @param progressText 一句真实进展摘要
 * @param pendingCount 待审批与待提问总数
 * @param taskStartedAt 当前任务开始时间（可空）
 * @param updatedAt 最近活动时间
 * @param lastSequence 已观察事件序号
 * @param stale 是否为过期快照降级结果
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
public record SessionMonitorItemResponse(
        String key,
        SessionMonitorKind kind,
        UUID projectId,
        UUID workspaceId,
        UUID conversationSessionId,
        String title,
        SessionMonitorStatus status,
        String progressText,
        int pendingCount,
        Instant taskStartedAt,
        Instant updatedAt,
        long lastSequence,
        boolean stale) {
    /**
     * 规范化非空字符串与数值下界。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public SessionMonitorItemResponse {
        key = Objects.requireNonNull(key, "key");
        title = Objects.requireNonNullElse(title, "");
        progressText = Objects.requireNonNullElse(progressText, "");
        pendingCount = Math.max(0, pendingCount);
        lastSequence = Math.max(0L, lastSequence);
    }
}
