package com.nexumcraft.platform.session.repository;

import com.nexumcraft.platform.session.domain.ConversationSession;
import com.nexumcraft.platform.session.domain.ConversationSessionStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** 快速会话元数据持久化接口，所有查询都绑定平台和用户范围。 */
public interface ConversationSessionRepository extends JpaRepository<ConversationSession, UUID> {
    Optional<ConversationSession> findByPlatformIdAndOwnerIdAndId(
            String platformId, UUID ownerId, UUID id);

    Optional<ConversationSession> findByPlatformIdAndId(String platformId, UUID id);

    Optional<ConversationSession> findByPlatformIdAndOwnerIdAndIdempotencyScopeAndIdempotencyKey(
            String platformId, UUID ownerId, String idempotencyScope, String idempotencyKey);

    @Query(value = """
            SELECT s.*
              FROM conversation_sessions s
             WHERE s.platform_id = :platformId
               AND s.owner_id = :ownerId
               AND s.status = :status
               AND (:query = '' OR LOWER(s.title) LIKE LOWER(CONCAT('%', :query, '%')))
               AND (:tagId IS NULL OR EXISTS (
                   SELECT 1 FROM conversation_session_tags st
                    WHERE st.session_id = s.id AND st.tag_id = :tagId
               ))
             ORDER BY s.updated_at DESC, s.id DESC
            """,
            countQuery = """
            SELECT COUNT(*)
              FROM conversation_sessions s
             WHERE s.platform_id = :platformId
               AND s.owner_id = :ownerId
               AND s.status = :status
               AND (:query = '' OR LOWER(s.title) LIKE LOWER(CONCAT('%', :query, '%')))
               AND (:tagId IS NULL OR EXISTS (
                   SELECT 1 FROM conversation_session_tags st
                    WHERE st.session_id = s.id AND st.tag_id = :tagId
               ))
            """, nativeQuery = true)
    Page<ConversationSession> findPageByUpdatedAt(
            String platformId, UUID ownerId, String status, String query, UUID tagId, Pageable pageable);

    @Query(value = """
            SELECT s.*
              FROM conversation_sessions s
             WHERE s.platform_id = :platformId
               AND s.owner_id = :ownerId
               AND s.status = :status
               AND (:query = '' OR LOWER(s.title) LIKE LOWER(CONCAT('%', :query, '%')))
               AND (:tagId IS NULL OR EXISTS (
                   SELECT 1 FROM conversation_session_tags st
                    WHERE st.session_id = s.id AND st.tag_id = :tagId
               ))
             ORDER BY s.created_at DESC, s.id DESC
            """,
            countQuery = """
            SELECT COUNT(*) FROM conversation_sessions s
             WHERE s.platform_id = :platformId AND s.owner_id = :ownerId
               AND s.status = :status
               AND (:query = '' OR LOWER(s.title) LIKE LOWER(CONCAT('%', :query, '%')))
               AND (:tagId IS NULL OR EXISTS (
                   SELECT 1 FROM conversation_session_tags st
                    WHERE st.session_id = s.id AND st.tag_id = :tagId
               ))
            """, nativeQuery = true)
    Page<ConversationSession> findPageByCreatedAt(
            String platformId, UUID ownerId, String status, String query, UUID tagId, Pageable pageable);

    @Query(value = """
            SELECT s.*
              FROM conversation_sessions s
             WHERE s.platform_id = :platformId
               AND s.owner_id = :ownerId
               AND s.status = :status
               AND (:query = '' OR LOWER(s.title) LIKE LOWER(CONCAT('%', :query, '%')))
               AND (:tagId IS NULL OR EXISTS (
                   SELECT 1 FROM conversation_session_tags st
                    WHERE st.session_id = s.id AND st.tag_id = :tagId
               ))
             ORDER BY s.last_message_at DESC NULLS LAST, s.id DESC
            """,
            countQuery = """
            SELECT COUNT(*) FROM conversation_sessions s
             WHERE s.platform_id = :platformId AND s.owner_id = :ownerId
               AND s.status = :status
               AND (:query = '' OR LOWER(s.title) LIKE LOWER(CONCAT('%', :query, '%')))
               AND (:tagId IS NULL OR EXISTS (
                   SELECT 1 FROM conversation_session_tags st
                    WHERE st.session_id = s.id AND st.tag_id = :tagId
               ))
            """, nativeQuery = true)
    Page<ConversationSession> findPageByLastMessageAt(
            String platformId, UUID ownerId, String status, String query, UUID tagId, Pageable pageable);

    @Query(value = "SELECT s.* FROM conversation_sessions s WHERE s.platform_id = :platformId "
            + "AND s.status = :status AND (:query = '' OR LOWER(s.title) LIKE LOWER(CONCAT('%', :query, '%'))) "
            + "AND (:tagId IS NULL OR EXISTS (SELECT 1 FROM conversation_session_tags st "
            + "WHERE st.session_id = s.id AND st.tag_id = :tagId)) "
            + "ORDER BY s.updated_at DESC, s.id DESC",
            countQuery = "SELECT COUNT(*) FROM conversation_sessions s WHERE s.platform_id = :platformId "
                    + "AND s.status = :status AND (:query = '' OR LOWER(s.title) LIKE LOWER(CONCAT('%', :query, '%'))) "
                    + "AND (:tagId IS NULL OR EXISTS (SELECT 1 FROM conversation_session_tags st "
                    + "WHERE st.session_id = s.id AND st.tag_id = :tagId))", nativeQuery = true)
    Page<ConversationSession> findPageByPlatformUpdatedAt(
            @Param("platformId") String platformId, @Param("status") String status,
            @Param("query") String query, @Param("tagId") UUID tagId, Pageable pageable);

    @Query(value = "SELECT s.* FROM conversation_sessions s WHERE s.platform_id = :platformId "
            + "AND s.status = :status AND (:query = '' OR LOWER(s.title) LIKE LOWER(CONCAT('%', :query, '%'))) "
            + "AND (:tagId IS NULL OR EXISTS (SELECT 1 FROM conversation_session_tags st "
            + "WHERE st.session_id = s.id AND st.tag_id = :tagId)) "
            + "ORDER BY s.created_at DESC, s.id DESC",
            countQuery = "SELECT COUNT(*) FROM conversation_sessions s WHERE s.platform_id = :platformId "
                    + "AND s.status = :status AND (:query = '' OR LOWER(s.title) LIKE LOWER(CONCAT('%', :query, '%'))) "
                    + "AND (:tagId IS NULL OR EXISTS (SELECT 1 FROM conversation_session_tags st "
                    + "WHERE st.session_id = s.id AND st.tag_id = :tagId))", nativeQuery = true)
    Page<ConversationSession> findPageByPlatformCreatedAt(
            @Param("platformId") String platformId, @Param("status") String status,
            @Param("query") String query, @Param("tagId") UUID tagId, Pageable pageable);

    @Query(value = "SELECT s.* FROM conversation_sessions s WHERE s.platform_id = :platformId "
            + "AND s.status = :status AND (:query = '' OR LOWER(s.title) LIKE LOWER(CONCAT('%', :query, '%'))) "
            + "AND (:tagId IS NULL OR EXISTS (SELECT 1 FROM conversation_session_tags st "
            + "WHERE st.session_id = s.id AND st.tag_id = :tagId)) "
            + "ORDER BY s.last_message_at DESC NULLS LAST, s.id DESC",
            countQuery = "SELECT COUNT(*) FROM conversation_sessions s WHERE s.platform_id = :platformId "
                    + "AND s.status = :status AND (:query = '' OR LOWER(s.title) LIKE LOWER(CONCAT('%', :query, '%'))) "
                    + "AND (:tagId IS NULL OR EXISTS (SELECT 1 FROM conversation_session_tags st "
                    + "WHERE st.session_id = s.id AND st.tag_id = :tagId))", nativeQuery = true)
    Page<ConversationSession> findPageByPlatformLastMessageAt(
            @Param("platformId") String platformId, @Param("status") String status,
            @Param("query") String query, @Param("tagId") UUID tagId, Pageable pageable);
}
