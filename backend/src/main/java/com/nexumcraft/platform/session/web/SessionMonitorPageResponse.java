package com.nexumcraft.platform.session.web;

import java.util.List;

/**
 * 会话监控分页响应（page 从 0 开始，hasNext 表示有界候选池内仍有下一页，recentItems 为请求的最近目标列表）。
 *
 * @param items 当前页监控项
 * @param page 当前页码（0 起始）
 * @param pageSize 当前每页条数
 * @param hasNext 是否还有下一页
 * @param recentItems 按 recentKeys 请求顺序排列的最近目标监控项（非 null）
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
public record SessionMonitorPageResponse(
        List<SessionMonitorItemResponse> items,
        int page,
        int pageSize,
        boolean hasNext,
        List<SessionMonitorItemResponse> recentItems) {
    /**
     * 防御性复制列表为不可变集合。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public SessionMonitorPageResponse {
        items = items == null ? List.of() : List.copyOf(items);
        recentItems = recentItems == null ? List.of() : List.copyOf(recentItems);
    }

    /**
     * 兼容不带最近目标列表的四参数构造器。
     *
     * @param items 当前页监控项
     * @param page 当前页码（0 起始）
     * @param pageSize 当前每页条数
     * @param hasNext 是否还有下一页
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public SessionMonitorPageResponse(List<SessionMonitorItemResponse> items, int page, int pageSize, boolean hasNext) {
        this(items, page, pageSize, hasNext, List.of());
    }
}
