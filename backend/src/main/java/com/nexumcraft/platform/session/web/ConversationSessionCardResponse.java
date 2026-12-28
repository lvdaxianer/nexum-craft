package com.nexumcraft.platform.session.web;

import com.nexumcraft.platform.session.domain.ConversationSession;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** 快速会话列表卡片响应；不包含运行时正文或消息历史。 */
public record ConversationSessionCardResponse(
        UUID id,
        String title,
        String titleSource,
        String status,
        UUID workspaceId,
        UUID forkedFromId,
        Instant lastMessageAt,
        Instant updatedAt,
        List<ConversationTagResponse> tags,
        Long personalSkillVersion) {
    /**
     * 将会话元数据与已经批量组装的标签转换成卡片。
     *
     * @param session 会话元数据
     * @param tags 当前会话可见标签
     * @return 会话卡片
     * @author lvdaxianer@yeah.net
     * @date 2026-12-28
     */
    public static ConversationSessionCardResponse from(
            ConversationSession session, List<ConversationTagResponse> tags) {
        return new ConversationSessionCardResponse(
                session.getId(), session.getTitle(),
                session.getTitleSource() == null ? null : session.getTitleSource().name(),
                session.getStatus() == null ? null : session.getStatus().name(),
                session.getWorkspaceId(), session.getForkedFromId(),
                session.getLastMessageAt(), session.getUpdatedAt(),
                tags == null ? List.of() : List.copyOf(tags), session.getPersonalSkillVersion());
    }
}
