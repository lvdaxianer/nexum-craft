package com.nexumcraft.platform.project.web;

import java.util.UUID;
import java.util.List;

import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.project.domain.ProjectScenario;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 项目创建和更新请求。
 *
 * @param name 项目名称
 * @param description 项目描述
 * @param context 项目长期上下文
 * @param scenario 云端工作场景
 * @param type 项目类型
 * @param source 旧单仓库或普通目录来源
 * @param repositories Git 仓库配置列表
 * @param textModelId 文本生成模型 ID
 * @param multimodalModelId 多模态模型 ID
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public record ProjectRequest(
        @NotBlank @Size(max = 128) String name,
        @Size(max = 500) String description,
        @Size(max = 32000) String context,
        ProjectScenario scenario,
        @NotNull ProjectType type,
        @Size(max = 512) String source,
        @NotNull UUID textModelId,
        @NotNull UUID multimodalModelId,
        UUID templateId,
        Integer templateVersion,
        UUID promptId,
        List<UUID> skillIds,
        List<ProjectRepositoryRequest> repositories) {
    public ProjectRequest {
        description = description == null ? "" : description;
        context = context == null ? "" : context;
        scenario = scenario == null ? ProjectScenario.DELIVERY : scenario;
        source = source == null ? "" : source;
        skillIds = skillIds == null ? List.of() : List.copyOf(skillIds);
        repositories = repositories == null ? List.of() : List.copyOf(repositories);
    }
}
