package com.nexumcraft.platform.session.monitor;

import java.time.Instant;
import java.util.UUID;

/**
 * 独立快速会话候选查询投影记录。
 *
 * @param id 快速会话平台标识
 * @param title 快速会话标题
 * @param runtimeSessionId Runtime 会话标识
 * @param lastMessageAt 最近消息时间
 * @param updatedAt 最近元数据更新时间
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
public record QuickMonitorCandidate(
        UUID id, String title, String runtimeSessionId, Instant lastMessageAt, Instant updatedAt) {
}
