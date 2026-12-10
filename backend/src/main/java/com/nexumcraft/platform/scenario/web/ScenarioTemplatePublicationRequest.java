package com.nexumcraft.platform.scenario.web;

import jakarta.validation.constraints.PositiveOrZero;

/** 场景模板发布状态请求。 */
public record ScenarioTemplatePublicationRequest(
        boolean published,
        @PositiveOrZero long lockVersion) {
}
