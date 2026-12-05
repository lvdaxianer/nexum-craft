package com.nexumcraft.platform.skill.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** Skill 发布/下架请求。 */
public record SkillPublicationRequest(
        @NotNull Boolean published,
        @PositiveOrZero long version) {
}
