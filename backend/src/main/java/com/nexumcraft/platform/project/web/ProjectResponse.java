package com.nexumcraft.platform.project.web;

import java.util.UUID;

import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.domain.ProjectTemplateSnapshot;
import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.project.domain.ProjectScenario;
import java.time.Instant;
import java.util.List;

/**
 * 项目及其模型绑定响应。
 *
 * @param id 项目 ID
 * @param name 项目名称
 * @param description 项目描述
 * @param context 项目长期上下文
 * @param scenario 云端工作场景
 * @param type 项目类型
 * @param source 项目来源
 * @param workspaceCount 工作区数量
 * @param memberCount 成员数量
 * @param updatedAt 最后更新时间
 * @param textModel 文本生成模型摘要
 * @param multimodalModel 多模态模型摘要
 * @param archived 是否已归档
 * @param repositories 项目 Git 仓库配置
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public record ProjectResponse(
        UUID id,
        String name,
        String description,
        String context,
        ProjectScenario scenario,
        ProjectType type,
        String source,
        UUID templateId,
        Integer templateVersion,
        String templateName,
        int workspaceCount,
        int memberCount,
        Instant updatedAt,
        ModelSummary textModel,
        ModelSummary multimodalModel,
        boolean archived,
        List<ProjectRepositoryResponse> repositories) {
    public ProjectResponse(
            UUID id, String name, String description, String context, ProjectScenario scenario, ProjectType type,
            String source, UUID templateId, Integer templateVersion, String templateName,
            int workspaceCount, int memberCount, Instant updatedAt, ModelSummary textModel,
            ModelSummary multimodalModel, boolean archived) {
        this(id, name, description, context, scenario, type, source, templateId, templateVersion, templateName,
                workspaceCount, memberCount, updatedAt, textModel, multimodalModel, archived, List.of());
    }

    public static ProjectResponse from(
            ProjectConfiguration project, ModelSummary textModel, ModelSummary multimodalModel,
            ProjectTemplateSnapshot templateSnapshot, List<ProjectRepositoryResponse> repositories) {
        return new ProjectResponse(
                project.getId(), project.getName(), project.getDescription(), project.getContext(), project.getScenario(),
                project.getType(), project.getSource(),
                templateSnapshot == null ? null : templateSnapshot.getSourceTemplateId(),
                templateSnapshot == null ? null : templateSnapshot.getSourceTemplateVersion(),
                templateSnapshot == null ? null : templateSnapshot.getTemplateName(), 0, 1,
                project.getUpdatedAt(), textModel, multimodalModel, project.isArchived(), repositories);
    }

    public static ProjectResponse from(
            ProjectConfiguration project, ModelSummary textModel, ModelSummary multimodalModel,
            ProjectTemplateSnapshot templateSnapshot) {
        return from(project, textModel, multimodalModel, templateSnapshot, List.of());
    }
}
