package com.nexumcraft.platform.prompt.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Prompt 审核请求。 */
public record PromptReviewRequest(
        @NotBlank String decision,
        @NotNull Long lockVersion,
        String comment) {
}
