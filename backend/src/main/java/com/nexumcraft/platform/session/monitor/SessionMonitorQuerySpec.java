package com.nexumcraft.platform.session.monitor;

import java.util.List;
import java.util.UUID;

/**
 * 监控页面缓存键（包含平台、主体归属与最近目标键集合，避免跨用户或跨最近键集合共享结果）。
 *
 * @param platformId 平台标识
 * @param actorId 主体用户 ID
 * @param platformWide 是否管理员平台范围
 * @param page 页码（0 起始）
 * @param size 每页条数
 * @param recentKeys 规范化后的最近目标键列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
public record SessionMonitorQuerySpec(
        String platformId, UUID actorId, boolean platformWide, int page, int size, List<String> recentKeys) {
    /**
     * 规范化最近目标键为不可变副本。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public SessionMonitorQuerySpec {
        recentKeys = recentKeys == null ? List.of() : List.copyOf(recentKeys);
    }

    /**
     * 兼容不带最近目标键的五参数构造器。
     *
     * @param platformId 平台标识
     * @param actorId 主体用户 ID
     * @param platformWide 是否管理员平台范围
     * @param page 页码（0 起始）
     * @param size 每页条数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public SessionMonitorQuerySpec(String platformId, UUID actorId, boolean platformWide, int page, int size) {
        this(platformId, actorId, platformWide, page, size, List.of());
    }
}
