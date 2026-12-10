package com.nexumcraft.platform.prompt.web;

import jakarta.validation.constraints.NotNull;

/** Prompt 公开发布或下架请求。 */
public record PromptPublicationRequest(
        @NotNull Boolean published,
        @NotNull Long lockVersion) {
}
