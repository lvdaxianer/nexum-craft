package com.nexumcraft.platform.session.monitor;

import java.util.Objects;
import java.util.UUID;

/**
 * 监控候选批量 SQL 查询范围参数。
 *
 * @param platformId 平台标识
 * @param actorId 当前主体用户 ID
 * @param platformWide 是否平台管理员可见当前平台全量
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
public record SessionMonitorCandidateQuery(String platformId, UUID actorId, boolean platformWide) {
    /**
     * 校验非空范围字段。
     *
     * @param platformId 平台标识
     * @param actorId 当前主体用户 ID
     * @param platformWide 是否平台范围
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public SessionMonitorCandidateQuery {
        Objects.requireNonNull(platformId, "platformId");
        Objects.requireNonNull(actorId, "actorId");
    }
}
