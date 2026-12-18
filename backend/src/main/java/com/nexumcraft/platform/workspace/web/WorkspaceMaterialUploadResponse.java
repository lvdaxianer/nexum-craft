package com.nexumcraft.platform.workspace.web;

import java.util.List;

/** 工作区多文件资料上传汇总结果。 */
public record WorkspaceMaterialUploadResponse(
        List<WorkspaceMaterialUploadFileResponse> files,
        int uploadedCount,
        int failedCount) {
}
