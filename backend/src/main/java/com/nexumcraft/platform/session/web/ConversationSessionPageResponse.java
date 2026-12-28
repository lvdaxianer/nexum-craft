package com.nexumcraft.platform.session.web;

import java.util.List;

/** 带稳定分页元数据的快速会话列表响应。 */
public record ConversationSessionPageResponse(
        List<ConversationSessionCardResponse> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext) {
    public ConversationSessionPageResponse {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
