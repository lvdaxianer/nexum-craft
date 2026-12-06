package com.nexumcraft.platform.workspace.web;

import java.util.List;

/** 文件级差异分页响应。 */
public record WorkspaceDiffListResponse(
        List<WorkspaceDiffFileResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages) {
}
