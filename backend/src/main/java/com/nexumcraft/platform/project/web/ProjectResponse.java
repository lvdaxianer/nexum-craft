package com.nexumcraft.platform.project.web;

import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.domain.ProjectType;
import java.time.Instant;

/**
 * 项目及其模型绑定响应。
 *
 * @param id 项目 ID
 * @param name 项目名称
 * @param description 项目描述
 * @param type 项目类型
 * @param source 项目来源
 * @param workspaceCount 工作区数量
 * @param memberCount 成员数量
 * @param updatedAt 最后更新时间
 * @param textModel 文本生成模型摘要
 * @param multimodalModel 多模态模型摘要
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public record ProjectResponse(
        Long id,
        String name,
        String description,
        ProjectType type,
        String source,
        int workspaceCount,
        int memberCount,
        Instant updatedAt,
        ModelSummary textModel,
        ModelSummary multimodalModel) {
    public static ProjectResponse from(
            ProjectConfiguration project, ModelSummary textModel, ModelSummary multimodalModel) {
        return new ProjectResponse(
                project.getId(), project.getName(), project.getDescription(), project.getType(),
                project.getSource(), 0, 1, project.getUpdatedAt(), textModel, multimodalModel);
    }
}
