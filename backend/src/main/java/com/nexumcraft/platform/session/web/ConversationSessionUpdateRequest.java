package com.nexumcraft.platform.session.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 快速会话手动重命名请求。 */
public record ConversationSessionUpdateRequest(
        @NotBlank @Size(max = 255) String title) {
    public ConversationSessionUpdateRequest {
        title = title == null ? null : title.trim();
    }
}
