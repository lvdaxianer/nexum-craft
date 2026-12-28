package com.nexumcraft.platform.workspace.web;

import com.nexumcraft.platform.workspace.domain.WorkspaceVersionFile;

/**
 * 版本 manifest 文件条目。
 *
 * @param path 相对 manifest 路径
 * @param blobHash 内容摘要
 * @param sizeBytes 文件大小
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public record WorkspaceVersionFileResponse(
        String path, String blobHash, long sizeBytes, boolean blobIndexed) {
    /** 将领域 manifest 条目映射为 API 响应。 */
    public static WorkspaceVersionFileResponse from(WorkspaceVersionFile file, boolean blobIndexed) {
        return new WorkspaceVersionFileResponse(file.getPath(), file.getBlobHash(),
                file.getSizeBytes(), blobIndexed);
    }
}
