package com.nexumcraft.platform.session.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 会话标签创建或重命名请求。 */
public record ConversationTagRequest(
        @NotBlank @Size(max = 64) String name,
        @NotBlank @Size(max = 32) String color) {
    public ConversationTagRequest {
        name = name == null ? null : name.trim();
        color = color == null ? null : color.trim();
    }
}
