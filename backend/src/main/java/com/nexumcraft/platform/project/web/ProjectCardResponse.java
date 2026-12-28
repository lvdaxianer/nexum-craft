package com.nexumcraft.platform.project.web;

import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.domain.ProjectScenario;
import com.nexumcraft.platform.project.domain.ProjectType;
import java.time.Instant;
import java.util.UUID;

/** 项目卡片列表响应，不包含详情关联资源。 */
public record ProjectCardResponse(
        UUID id,
        String name,
        String description,
        ProjectScenario scenario,
        ProjectType type,
        String source,
        int workspaceCount,
        int memberCount,
        Instant updatedAt,
        boolean archived) {
    public static ProjectCardResponse from(ProjectConfiguration project, int workspaceCount) {
        return new ProjectCardResponse(
                project.getId(), project.getName(), project.getDescription(), project.getScenario(),
                project.getType(), project.getSource(), workspaceCount, 1,
                project.getUpdatedAt(), project.isArchived());
    }
}
