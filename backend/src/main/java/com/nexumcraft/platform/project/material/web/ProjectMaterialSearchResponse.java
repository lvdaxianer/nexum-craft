package com.nexumcraft.platform.project.material.web;

import com.nexumcraft.platform.project.material.domain.ProjectMaterial;
import com.nexumcraft.platform.project.material.domain.ProjectMaterialStatus;
import java.util.List;
import java.util.UUID;

/** 项目资料搜索结果。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-24
 */
public record ProjectMaterialSearchResponse(
        UUID id,
        UUID projectId,
        String title,
        String groupName,
        List<String> tags,
        ProjectMaterialStatus status,
        String snippet,
        int currentVersion,
        Long version) {
    /** 从资料实体和搜索摘要创建响应。 */
    public static ProjectMaterialSearchResponse from(ProjectMaterial material, List<String> tags,
                                                     String snippet) {
        return new ProjectMaterialSearchResponse(material.getId(), material.getProjectId(),
                material.getTitle(), material.getGroupName(), tags, material.getStatus(), snippet,
                material.getCurrentVersion(), material.getLockVersion());
    }
}
