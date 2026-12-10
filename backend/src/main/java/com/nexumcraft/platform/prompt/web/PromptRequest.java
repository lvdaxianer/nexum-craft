package com.nexumcraft.platform.prompt.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Prompt 创建或编辑请求。 */
public record PromptRequest(
        @NotBlank @Size(max = 128) String name,
        @Size(max = 500) String description,
        List<@Size(max = 64) String> tags,
        @NotBlank @Size(max = 20000) String content) {
    /** 规范化可选字段。 */
    public PromptRequest {
        description = description == null ? "" : description.trim();
        tags = tags == null ? List.of() : List.copyOf(tags);
    }
}
