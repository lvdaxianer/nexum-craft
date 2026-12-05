package com.nexumcraft.platform.dashboard.web;

import com.nexumcraft.platform.project.domain.ProjectType;
import java.time.Instant;

/** 工作台最近项目摘要。 */
public record DashboardProjectResponse(
        Long id,
        String name,
        ProjectType type,
        int workspaceCount,
        Instant updatedAt,
        String accent) {
}
