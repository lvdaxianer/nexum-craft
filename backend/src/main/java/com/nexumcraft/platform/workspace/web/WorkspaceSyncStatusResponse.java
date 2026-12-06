package com.nexumcraft.platform.workspace.web;

import java.time.Instant;

/**
 * 单个受管 scope 的同步状态。
 *
 * @param scopeDir 受管目录
 * @param state synced、syncing 或 failed
 * @param pendingCount pending 与 uploading 数量
 * @param lastSyncedAt 最近成功同步时间
 * @param failedCount 失败条目数量
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public record WorkspaceSyncStatusResponse(
        String scopeDir,
        String state,
        long pendingCount,
        Instant lastSyncedAt,
        long failedCount) {
}
