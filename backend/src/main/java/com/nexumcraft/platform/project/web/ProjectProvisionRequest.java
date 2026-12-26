package com.nexumcraft.platform.project.web;

import java.util.UUID;
import java.util.List;

import com.nexumcraft.platform.project.domain.ProjectScenario;
import com.nexumcraft.platform.project.domain.ProjectType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 项目、首个工作区和首个会话的一体化初始化请求。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-13
 */
public record ProjectProvisionRequest(
        @NotBlank @Size(max = 128) String name,
        @Size(max = 500) String description,
        @Size(max = 32000) String context,
        @NotNull ProjectScenario scenario,
        @NotNull ProjectType type,
        @Size(max = 512) String source,
        @Size(max = 128) String branch,
        @NotNull UUID textModelId,
        @NotNull UUID multimodalModelId,
        @NotBlank @Size(max = 128) String idempotencyKey,
        UUID templateId,
        Integer templateVersion,
        UUID promptId,
        List<UUID> skillIds,
        List<ProjectRepositoryRequest> repositories) {
    public ProjectProvisionRequest {
        description = description == null ? "" : description;
        context = context == null ? "" : context;
        source = source == null ? "" : source;
        branch = branch == null ? "" : branch;
        skillIds = skillIds == null ? List.of() : List.copyOf(skillIds);
        repositories = repositories == null ? List.of() : List.copyOf(repositories);
    }
}
