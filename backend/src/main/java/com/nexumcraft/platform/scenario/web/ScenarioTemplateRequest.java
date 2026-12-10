package com.nexumcraft.platform.scenario.web;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/** 创建场景模板请求。 */
public record ScenarioTemplateRequest(
        @NotNull @Size(min = 1, max = 128) String name,
        @Size(max = 32) String icon,
        @Size(max = 500) String description,
        @NotNull UUID promptId,
        @NotEmpty @Size(max = 20) List<@NotNull UUID> skillIds) {
}
