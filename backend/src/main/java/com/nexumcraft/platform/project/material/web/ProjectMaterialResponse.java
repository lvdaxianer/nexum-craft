package com.nexumcraft.platform.project.material.web;

import com.nexumcraft.platform.project.material.domain.ProjectMaterial;
import com.nexumcraft.platform.project.material.domain.ProjectMaterialStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** 项目资料详情。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-24
 */
public record ProjectMaterialResponse(
        UUID id,
        UUID projectId,
        String title,
        String content,
        String originalFilename,
        String contentType,
        Long fileSize,
        boolean downloadable,
        String groupName,
        List<String> tags,
        ProjectMaterialStatus status,
        boolean aiSearchable,
        int currentVersion,
        Long version,
        Instant updatedAt) {
    /** 从资料实体创建详情响应。 */
    public static ProjectMaterialResponse from(ProjectMaterial material, List<String> tags) {
        return new ProjectMaterialResponse(material.getId(), material.getProjectId(),
                material.getTitle(), material.getContent(), material.getOriginalFilename(),
                material.getContentType(), material.getFileSize(), material.isDownloadable(),
                material.getGroupName(), tags,
                material.getStatus(), material.isAiSearchable(), material.getCurrentVersion(),
                material.getLockVersion(), material.getUpdatedAt());
    }
}
