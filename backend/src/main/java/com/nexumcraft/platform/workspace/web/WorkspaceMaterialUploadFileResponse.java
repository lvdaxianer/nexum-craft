package com.nexumcraft.platform.workspace.web;

/** 工作区资料单文件上传结果。 */
public record WorkspaceMaterialUploadFileResponse(
        String filename,
        String path,
        long size,
        WorkspaceMaterialUploadStatus status,
        String errorCode,
        String message,
        boolean retryable) {
}
