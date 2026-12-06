package com.nexumcraft.platform.workspace.service;

import java.util.List;

/**
 * 稳定排序后的完整 scope manifest。
 *
 * @param files manifest 文件项
 * @param manifestHash manifest 内容摘要
 * @param totalBytes 文件总大小
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public record WorkspaceManifestSnapshot(
        List<WorkspaceManifestFile> files,
        String manifestHash,
        long totalBytes) {
    /** 规范化为不可变文件列表。 */
    public WorkspaceManifestSnapshot {
        files = List.copyOf(files);
    }
}
