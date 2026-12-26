package com.nexumcraft.platform.session.monitor;

import java.util.UUID;

/**
 * 监控页面缓存键（包含平台与主体归属，避免跨用户共享结果）。
 *
 * @param platformId 平台标识
 * @param actorId 主体用户 ID
 * @param platformWide 是否管理员平台范围
 * @param page 页码（0 起始）
 * @param size 每页条数
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
public record SessionMonitorQuerySpec(
        String platformId, UUID actorId, boolean platformWide, int page, int size) {
}
