package com.nexumcraft.platform.workspace.web;

import com.nexumcraft.platform.workspace.domain.WorkspaceVersion;
import java.time.Instant;
import java.util.UUID;

/**
 * 工作区版本摘要，不暴露物理路径。
 *
 * @param id 版本标识
 * @param scopeDir 受管目录
 * @param kind 版本类型
 * @param versionNo 用户可见版本号
 * @param label 版本说明
 * @param fileCount 文件数量
 * @param totalBytes 文件总大小
 * @param manifestHash manifest 摘要
 * @param createdBy 创建者
 * @param createdAt 创建时间
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public record WorkspaceVersionSummaryResponse(
        UUID id,
        String scopeDir,
        String kind,
        Integer versionNo,
        String label,
        int fileCount,
        long totalBytes,
        String manifestHash,
        String createdBy,
        Instant createdAt) {
    /** 将领域版本映射为 API 摘要。 */
    public static WorkspaceVersionSummaryResponse from(WorkspaceVersion version) {
        return new WorkspaceVersionSummaryResponse(
                version.getId(), version.getScopeDir(), version.getKind().name().toLowerCase(),
                version.getVersionNo(), version.getLabel(), version.getFileCount(),
                version.getTotalBytes(), version.getManifestHash(), version.getCreatedBy(),
                version.getCreatedAt());
    }
}
