package com.nexumcraft.platform.scenario.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * 更新场景模板草稿请求。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
public record ScenarioTemplateUpdateRequest(
        @NotNull @Size(min = 1, max = 128) String name,
        @Size(max = 32) String icon,
        @Size(max = 500) String description,
        @NotNull UUID promptId,
        @Size(max = 20) List<@NotNull UUID> skillIds,
        @PositiveOrZero long lockVersion) {
}
