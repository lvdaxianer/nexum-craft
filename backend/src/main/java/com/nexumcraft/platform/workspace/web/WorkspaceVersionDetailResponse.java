package com.nexumcraft.platform.workspace.web;

import java.util.List;

/**
 * 版本详情及分页 manifest。
 *
 * @param version 版本摘要
 * @param files 当前页 manifest 文件
 * @param page 页码
 * @param size 页大小
 * @param totalElements manifest 总条目数
 * @param totalPages manifest 总页数
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public record WorkspaceVersionDetailResponse(
        WorkspaceVersionSummaryResponse version,
        List<WorkspaceVersionFileResponse> files,
        int page,
        int size,
        long totalElements,
        int totalPages) {
}
