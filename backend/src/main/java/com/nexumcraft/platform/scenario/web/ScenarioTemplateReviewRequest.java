package com.nexumcraft.platform.scenario.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;

/** 场景模板审核请求。 */
public record ScenarioTemplateReviewRequest(
        @NotBlank String decision,
        @PositiveOrZero long lockVersion,
        String comment) {
}
