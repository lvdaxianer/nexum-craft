package com.nexumcraft.platform.common.api;

import java.util.List;

/**
 * 平台列表接口统一分页响应。
 *
 * @param items 当前页数据
 * @param page 当前页码，从 1 开始
 * @param pageSize 当前页大小
 * @param total 符合条件的总条数
 * @param totalPages 总页数
 * @param <T> 数据项类型
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public record PageResponse<T>(
        List<T> items,
        int page,
        int pageSize,
        long total,
        int totalPages) {
    /**
     * 规范化分页数据，避免响应暴露可变集合。
     *
     * @param items 当前页数据
     * @param page 当前页码
     * @param pageSize 当前页大小
     * @param total 总条数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public PageResponse {
        items = items == null ? List.of() : List.copyOf(items);
    }

    /**
     * 根据总条数构造分页响应。
     *
     * @param items 当前页数据
     * @param page 当前页码
     * @param pageSize 当前页大小
     * @param total 总条数
     * @param <T> 数据项类型
     * @return 分页响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public static <T> PageResponse<T> of(
            List<T> items, int page, int pageSize, long total) {
        int totalPages = total == 0 ? 0 : (int) Math.ceil((double) total / pageSize);
        return new PageResponse<>(items, page, pageSize, total, totalPages);
    }
}
