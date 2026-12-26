package com.nexumcraft.platform.session.monitor;

import com.nexumcraft.platform.session.web.SessionMonitorItemResponse;
import java.util.Comparator;
import java.util.Optional;

/**
 * 将候选目标与 Runtime 快照映射为对外监控响应项及稳定排序比较器。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
public final class SessionMonitorItemMapper {
    /** 优先级权重升序、活动时间倒序、稳定键字典序的比较器。 */
    public static final Comparator<SessionMonitorItemResponse> SORT_ORDER =
            Comparator.comparingInt((SessionMonitorItemResponse item) -> item.status().priority())
                    .thenComparing(SessionMonitorItemResponse::updatedAt, Comparator.reverseOrder())
                    .thenComparing(SessionMonitorItemResponse::key);

    /**
     * 工具类禁止实例化。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private SessionMonitorItemMapper() {
    }

    /**
     * 将成功快照或降级快照封装为非空响应项 Optional。
     *
     * @param candidate 来源目标候选
     * @param snapshot Runtime 快照（新拉取或历史最近成功快照）
     * @param stale 是否过期快照降级
     * @return 非空响应项 Optional
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public static Optional<SessionMonitorItemResponse> toItem(
            SessionMonitorCandidate candidate, RuntimeMonitorSnapshot snapshot, boolean stale) {
        SessionMonitorStatus status = SessionMonitorStatusResolver.resolveStatus(snapshot);
        String progress = SessionMonitorStatusResolver.resolveProgressText(snapshot, status);
        return Optional.of(new SessionMonitorItemResponse(
                candidate.key(), candidate.kind(), candidate.projectId(), candidate.workspaceId(),
                candidate.conversationSessionId(), candidate.title(), status, progress, snapshot.pendingCount(),
                snapshot.taskStartedAt(), candidate.updatedAt(), snapshot.lastSequence(), stale));
    }
}
