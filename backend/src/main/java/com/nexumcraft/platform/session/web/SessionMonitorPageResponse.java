package com.nexumcraft.platform.session.web;

import java.util.List;

/**
 * 会话监控分页响应（page 从 0 开始，hasNext 表示有界候选池内仍有下一页）。
 *
 * @param items 当前页监控项
 * @param page 当前页码（0 起始）
 * @param pageSize 当前每页条数
 * @param hasNext 是否还有下一页
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
public record SessionMonitorPageResponse(
        List<SessionMonitorItemResponse> items, int page, int pageSize, boolean hasNext) {
    /**
     * 防御性复制列表为不可变集合。
     *
     * @param items 当前页监控项
     * @param page 当前页码
     * @param pageSize 当前每页条数
     * @param hasNext 是否还有下一页
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public SessionMonitorPageResponse {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
