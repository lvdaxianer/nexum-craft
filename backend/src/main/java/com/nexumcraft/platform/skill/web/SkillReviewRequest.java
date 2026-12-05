package com.nexumcraft.platform.skill.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** Skill 审核请求。 */
public record SkillReviewRequest(
        @NotNull SkillReviewDecision decision,
        String comment,
        @PositiveOrZero long version) {
}
