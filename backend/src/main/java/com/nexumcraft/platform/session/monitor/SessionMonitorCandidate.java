package com.nexumcraft.platform.session.monitor;

import java.time.Instant;
import java.util.UUID;

/**
 * 合并两来源后的统一监控候选模型。
 *
 * @param kind 来源类型
 * @param key 监控稳定键
 * @param projectId 项目标识（仅工作区来源非空）
 * @param workspaceId 工作区标识（仅工作区来源非空）
 * @param conversationSessionId 快速会话平台标识（仅快速来源非空）
 * @param runtimeSessionId Runtime 会话标识（仅服务端内部读取状态使用，不返回浏览器）
 * @param title 显示标题
 * @param updatedAt 最近活动时间
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
public record SessionMonitorCandidate(
        SessionMonitorKind kind,
        String key,
        UUID projectId,
        UUID workspaceId,
        UUID conversationSessionId,
        String runtimeSessionId,
        String title,
        Instant updatedAt) {
    /**
     * 从工作区绑定候选构造统一模型。
     *
     * @param candidate 工作区候选投影
     * @return 统一监控候选
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public static SessionMonitorCandidate fromWorkspace(WorkspaceMonitorCandidate candidate) {
        String key = SessionMonitorConstants.WORKSPACE_KEY_PREFIX + candidate.workspaceId();
        return new SessionMonitorCandidate(
                SessionMonitorKind.WORKSPACE, key, candidate.projectId(), candidate.workspaceId(),
                null, candidate.runtimeSessionId(), safeText(candidate.title()), candidate.updatedAt());
    }

    /**
     * 从快速会话候选构造统一模型。
     *
     * @param candidate 快速会话候选投影
     * @return 统一监控候选
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public static SessionMonitorCandidate fromQuick(QuickMonitorCandidate candidate) {
        String key = SessionMonitorConstants.QUICK_KEY_PREFIX + candidate.id();
        return new SessionMonitorCandidate(
                SessionMonitorKind.QUICK, key, null, null, candidate.id(),
                candidate.runtimeSessionId(), safeText(candidate.title()), latestActivity(candidate));
    }

    /**
     * 规范化标题空值为空字符串。
     *
     * @param title 原始标题
     * @return 非空标题
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private static String safeText(String title) {
        return title == null ? "" : title;
    }

    /**
     * 取消息时间与更新时间的较晚值作为活动时间。
     *
     * @param candidate 快速会话投影
     * @return 最近活动时间
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private static Instant latestActivity(QuickMonitorCandidate candidate) {
        Instant lastMessage = candidate.lastMessageAt();
        Instant updated = candidate.updatedAt();
        if (lastMessage != null && (updated == null || lastMessage.isAfter(updated))) {
            // 最近消息晚于元数据修改时间时优先作为活跃排序依据。
            return lastMessage;
        }
        // 其余情况使用元数据更新时间（可空时兜底 epoch 由调用方排序保证稳定）。
        return updated != null ? updated : Instant.EPOCH;
    }
}
