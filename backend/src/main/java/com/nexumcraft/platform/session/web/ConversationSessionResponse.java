package com.nexumcraft.platform.session.web;

import com.nexumcraft.platform.session.domain.ConversationSession;
import com.nexumcraft.platform.session.domain.ConversationTag;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** 快速会话详情和列表项响应。 */
public record ConversationSessionResponse(
        UUID id,
        String title,
        String titleSource,
        String status,
        UUID workspaceId,
        UUID forkedFromId,
        Instant lastMessageAt,
        Instant updatedAt,
        String messageSummary,
        List<ConversationTagResponse> tags,
        Long personalSkillVersion) {
    public ConversationSessionResponse(
            UUID id, String title, String titleSource, String status, UUID workspaceId,
            UUID forkedFromId, Instant lastMessageAt, Instant updatedAt, String messageSummary,
            List<ConversationTagResponse> tags) {
        this(id, title, titleSource, status, workspaceId, forkedFromId, lastMessageAt,
                updatedAt, messageSummary, tags, null);
    }

    public static ConversationSessionResponse from(
            ConversationSession session, List<ConversationTag> tags) {
        return new ConversationSessionResponse(
                session.getId(), session.getTitle(),
                session.getTitleSource() == null ? null : session.getTitleSource().name(),
                session.getStatus() == null ? null : session.getStatus().name(),
                session.getWorkspaceId(), session.getForkedFromId(),
                session.getLastMessageAt(), session.getUpdatedAt(), "",
                tags == null ? List.of() : tags.stream().map(ConversationTagResponse::from).toList(),
                session.getPersonalSkillVersion());
    }
}
