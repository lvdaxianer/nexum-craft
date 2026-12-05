package com.nexumcraft.platform.skill.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** Skill 启停请求。 */
public record SkillEnabledRequest(
        @NotNull Boolean enabled,
        @PositiveOrZero long version) {
}
