package com.nexumcraft.platform.session.web;

import com.nexumcraft.platform.session.domain.ConversationTag;
import java.util.UUID;

/** 会话标签公共响应。 */
public record ConversationTagResponse(UUID id, String name, String color) {
    public static ConversationTagResponse from(ConversationTag tag) {
        return new ConversationTagResponse(tag.getId(), tag.getName(), tag.getColor());
    }
}
