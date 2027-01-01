package com.nexumcraft.platform.session.repository;

import com.nexumcraft.platform.session.domain.ConversationSession;
import com.nexumcraft.platform.session.domain.ConversationSessionStatus;
import com.nexumcraft.platform.session.monitor.QuickMonitorCandidate;
import com.nexumcraft.platform.session.monitor.SessionMonitorCandidateQuery;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/** 快速会话元数据持久化接口，所有查询都绑定平台和用户范围。 */
public interface ConversationSessionRepository extends JpaRepository<ConversationSession, UUID> {
    /**
     * 批量查询当前平台与归属范围内的未归档快速会话监控候选。
     *
     * @param filter 平台、主体与管理员范围过滤参数
     * @param pageable 分页与 LIMIT 约束
     * @return 快速会话候选投影列表
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Query("select new com.nexumcraft.platform.session.monitor.QuickMonitorCandidate("
            + "s.id, s.title, s.runtimeSessionId, s.lastMessageAt, s.updatedAt) "
            + "from ConversationSession s "
            + "where s.platformId = :#{#filter.platformId} "
            + "and s.status = com.nexumcraft.platform.session.domain.ConversationSessionStatus.ACTIVE "
            + "and (:#{#filter.platformWide} = true or s.ownerId = :#{#filter.actorId}) "
            + "order by coalesce(s.lastMessageAt, s.updatedAt) desc, s.id desc")
    List<QuickMonitorCandidate> findMonitorCandidates(
            @Param("filter") SessionMonitorCandidateQuery filter, Pageable pageable);

    /**
     * 按指定快速会话 ID 集合在相同平台与归属约束下批量查询监控候选。
     *
     * @param filter 平台、主体与管理员范围过滤参数
     * @param sessionIds 指定快速会话 ID 集合（非空有界）
     * @param pageable 分页与 LIMIT 约束
     * @return 命中的快速会话候选投影列表
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Query("select new com.nexumcraft.platform.session.monitor.QuickMonitorCandidate("
            + "s.id, s.title, s.runtimeSessionId, s.lastMessageAt, s.updatedAt) "
            + "from ConversationSession s "
            + "where s.platformId = :#{#filter.platformId} "
            + "and s.status = com.nexumcraft.platform.session.domain.ConversationSessionStatus.ACTIVE "
            + "and (:#{#filter.platformWide} = true or s.ownerId = :#{#filter.actorId}) "
            + "and s.id in :sessionIds")
    List<QuickMonitorCandidate> findMonitorCandidatesBySessionIds(
            @Param("filter") SessionMonitorCandidateQuery filter,
            @Param("sessionIds") List<UUID> sessionIds,
            Pageable pageable);

    Optional<ConversationSession> findByPlatformIdAndOwnerIdAndId(
            String platformId, UUID ownerId, UUID id);

    Optional<ConversationSession> findByPlatformIdAndId(String platformId, UUID id);

    Optional<ConversationSession> findByPlatformIdAndRuntimeSessionId(
            String platformId, String runtimeSessionId);

    /**
     * 按平台与操作者范围批量读取会话。
     *
     * @param platformId 平台标识
     * @param ownerId 操作者标识
     * @param platformWide 是否使用平台管理员范围
     * @param sessionIds 请求的会话标识
     * @return 当前范围内命中的会话
     */
    @Query("select s from ConversationSession s where s.platformId = :platformId "
            + "and s.id in :sessionIds "
            + "and (:platformWide = true or s.ownerId = :ownerId)")
    List<ConversationSession> findBatchByScope(
            @Param("platformId") String platformId,
            @Param("ownerId") UUID ownerId,
            @Param("platformWide") boolean platformWide,
            @Param("sessionIds") List<UUID> sessionIds);

    /**
     * 按平台与操作者范围批量锁定会话，供批量状态动作使用。
     *
     * @param platformId 平台标识
     * @param ownerId 操作者标识
     * @param platformWide 是否使用平台管理员范围
     * @param sessionIds 请求的会话标识
     * @return 当前范围内命中的会话
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ConversationSession s where s.platformId = :platformId "
            + "and s.id in :sessionIds "
            + "and (:platformWide = true or s.ownerId = :ownerId)")
    List<ConversationSession> findBatchForUpdate(
            @Param("platformId") String platformId,
            @Param("ownerId") UUID ownerId,
            @Param("platformWide") boolean platformWide,
            @Param("sessionIds") List<UUID> sessionIds);

    /**
     * 以条件更新推进 SSE 检查点，避免使用过期实体触发乐观锁冲突。
     * 每次调用只开启一个短写事务，并且只接受更大的序号。
     *
     * @param platformId 平台标识
     * @param sessionId 会话标识
     * @param sequence Runtime 事件序号
     * @return 实际更新的行数
     */
    @Transactional
    @Modifying
    @Query(value = """
            UPDATE conversation_sessions
               SET last_event_sequence = :sequence,
                   version = version + 1,
                   updated_at = CURRENT_TIMESTAMP
             WHERE platform_id = :platformId
               AND id = :sessionId
               AND status = 'ACTIVE'
               AND last_event_sequence < :sequence
            """, nativeQuery = true)
    int advanceEventSequence(String platformId, UUID sessionId, long sequence);

    /**
     * 以用户版本条件写入快速会话的个人 Skill 快照，不使用悲观写锁。
     *
     * @param platformId 平台标识
     * @param ownerId 会话拥有者
     * @param sessionId 会话标识
     * @param skillVersion 当前用户 Skill 版本
     * @param fingerprint Runtime 同步后的指纹
     * @param skillNames 已同步的 Skill 名称快照
     * @return 实际更新的行数
     */
    @Modifying
    @Query(value = """
            UPDATE conversation_sessions
               SET personal_skill_fingerprint = :fingerprint,
                   personal_skill_names = :skillNames,
                   personal_skill_version = :skillVersion,
                   version = version + 1,
                   updated_at = CURRENT_TIMESTAMP
             WHERE platform_id = :platformId
               AND owner_id = :ownerId
               AND id = :sessionId
               AND status = 'ACTIVE'
               AND (personal_skill_version IS NULL
                    OR personal_skill_version <= :skillVersion)
            """, nativeQuery = true)
    int updatePersonalSkillSnapshot(
            @Param("platformId") String platformId,
            @Param("ownerId") UUID ownerId,
            @Param("sessionId") UUID sessionId,
            @Param("skillVersion") long skillVersion,
            @Param("fingerprint") String fingerprint,
            @Param("skillNames") String skillNames);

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
