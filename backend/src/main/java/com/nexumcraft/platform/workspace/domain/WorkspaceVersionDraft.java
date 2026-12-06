package com.nexumcraft.platform.workspace.domain;

import java.util.UUID;

/**
 * 创建工作区版本所需的受校验数据。
 *
 * @param workspaceId 工作区标识
 * @param scopeDir 受管目录
 * @param kind 版本类型
 * @param versionNo 用户可见版本号
 * @param label 版本说明
 * @param manifestHash manifest 摘要
 * @param fileCount 文件数量
 * @param totalBytes 文件总大小
 * @param createdBy 创建者
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public record WorkspaceVersionDraft(
        UUID workspaceId,
        String scopeDir,
        WorkspaceVersionKind kind,
        Integer versionNo,
        String label,
        String manifestHash,
        int fileCount,
        long totalBytes,
        String createdBy) {
}
