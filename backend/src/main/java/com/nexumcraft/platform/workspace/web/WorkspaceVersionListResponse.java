package com.nexumcraft.platform.workspace.web;

import java.util.List;

/**
 * 分页版本列表。
 *
 * @param items 当前页版本
 * @param page 页码
 * @param size 页大小
 * @param totalElements 总数量
 * @param totalPages 总页数
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public record WorkspaceVersionListResponse(
        List<WorkspaceVersionSummaryResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages) {
}
