package com.nexumcraft.platform.workspace.web;

/**
 * 同步失败重试结果。
 *
 * @param scopeDir 受管目录
 * @param retriedCount 重置为 pending 的条目数量
 * @param status 重试后的状态
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public record WorkspaceSyncRetryResponse(
        String scopeDir,
        int retriedCount,
        WorkspaceSyncStatusResponse status) {
}
