package com.nexumcraft.platform.session.repository;

import com.nexumcraft.platform.session.domain.ConversationSession;
import java.util.Set;
import java.util.UUID;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/** 快速会话与标签的关联持久化接口。 */
public interface ConversationSessionTagRepository extends Repository<ConversationSession, UUID> {
    /** 当前页会话与标签关系的批量投影。 */
    interface SessionTagLink {
        UUID getSessionId();

        UUID getTagId();
    }

    @Query(value = "SELECT session_id AS sessionId, tag_id AS tagId "
            + "FROM conversation_session_tags WHERE session_id IN (:sessionIds)", nativeQuery = true)
    List<SessionTagLink> findTagLinksBySessionIdIn(@Param("sessionIds") Collection<UUID> sessionIds);

    @Query(value = "SELECT tag_id FROM conversation_session_tags WHERE session_id = :sessionId",
            nativeQuery = true)
    Set<UUID> findTagIdsBySessionId(UUID sessionId);

    @Modifying
    @Query(value = "INSERT INTO conversation_session_tags(session_id, tag_id, created_at) "
            + "VALUES (:sessionId, :tagId, CURRENT_TIMESTAMP)", nativeQuery = true)
    int add(UUID sessionId, UUID tagId);

    /**
     * 将源会话的全部标签关系一次性复制到目标会话，避免逐标签写入。
     *
     * @param sourceId 源会话标识
     * @param targetId 目标会话标识
     * @return 实际复制的标签关系数量
     * @author lvdaxianer@yeah.net
     * @date 2026-12-29
     */
    @Modifying
    @Query(value = "INSERT INTO conversation_session_tags(session_id, tag_id, created_at) "
            + "SELECT :targetId, tag_id, CURRENT_TIMESTAMP "
            + "FROM conversation_session_tags WHERE session_id = :sourceId",
            nativeQuery = true)
    int copyBySessionId(
            @Param("sourceId") UUID sourceId,
            @Param("targetId") UUID targetId);

    @Modifying
    @Query(value = "DELETE FROM conversation_session_tags WHERE session_id = :sessionId AND tag_id = :tagId",
            nativeQuery = true)
    int remove(UUID sessionId, UUID tagId);

    @Modifying
    @Query(value = "DELETE FROM conversation_session_tags WHERE session_id = :sessionId", nativeQuery = true)
    int deleteBySessionId(UUID sessionId);

    @Modifying
    @Query(value = "DELETE FROM conversation_session_tags WHERE session_id IN (:sessionIds)", nativeQuery = true)
    int deleteBySessionIdIn(@Param("sessionIds") Collection<UUID> sessionIds);

    @Modifying
    @Query(value = "DELETE FROM conversation_session_tags WHERE tag_id = :tagId", nativeQuery = true)
    int deleteByTagId(UUID tagId);
}
