package com.nexumcraft.platform.session.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.nexumcraft.platform.session.domain.SessionBinding;
import com.nexumcraft.platform.session.monitor.SessionMonitorCandidateQuery;
import com.nexumcraft.platform.session.monitor.WorkspaceMonitorCandidate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Nexum 会话业务绑定持久化接口。 */
public interface SessionBindingRepository extends JpaRepository<SessionBinding, UUID> {
    Optional<SessionBinding> findByPlatformIdAndWorkspaceId(String platformId, UUID workspaceId);

    Optional<SessionBinding> findByPlatformIdAndSessionId(String platformId, String sessionId);

    /**
     * 批量查询当前平台与归属范围内未归档的工作区会话绑定候选。
     *
     * @param filter 平台、主体与管理员范围过滤参数
     * @param pageable 分页与 LIMIT 约束
     * @return 工作区候选投影列表
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Query("select new com.nexumcraft.platform.session.monitor.WorkspaceMonitorCandidate("
            + "b.workspaceId, b.projectId, w.name, b.sessionId, b.updatedAt) "
            + "from SessionBinding b join WorkspaceConfiguration w on w.id = b.workspaceId "
            + "join ProjectConfiguration p on p.id = w.projectId "
            + "where b.platformId = :#{#filter.platformId} and w.platformId = :#{#filter.platformId} "
            + "and p.platformId = :#{#filter.platformId} "
            + "and b.status = com.nexumcraft.platform.session.domain.SessionBindingStatus.ACTIVE "
            + "and w.archived = false and p.archived = false and p.deleted = false "
            + "and (:#{#filter.platformWide} = true or p.ownerId = :#{#filter.actorId}) "
            + "order by b.updatedAt desc, b.id desc")
    List<WorkspaceMonitorCandidate> findMonitorCandidates(
            @Param("filter") SessionMonitorCandidateQuery filter, Pageable pageable);

    /**
     * 按指定工作区 ID 集合在相同平台与归属约束下批量查询监控候选。
     *
     * @param filter 平台、主体与管理员范围过滤参数
     * @param workspaceIds 指定工作区 ID 集合（非空有界）
     * @param pageable 分页与 LIMIT 约束
     * @return 命中的工作区候选投影列表
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Query("select new com.nexumcraft.platform.session.monitor.WorkspaceMonitorCandidate("
            + "b.workspaceId, b.projectId, w.name, b.sessionId, b.updatedAt) "
            + "from SessionBinding b join WorkspaceConfiguration w on w.id = b.workspaceId "
            + "join ProjectConfiguration p on p.id = w.projectId "
            + "where b.platformId = :#{#filter.platformId} and w.platformId = :#{#filter.platformId} "
            + "and p.platformId = :#{#filter.platformId} "
            + "and b.status = com.nexumcraft.platform.session.domain.SessionBindingStatus.ACTIVE "
            + "and w.archived = false and p.archived = false and p.deleted = false "
            + "and (:#{#filter.platformWide} = true or p.ownerId = :#{#filter.actorId}) "
            + "and b.workspaceId in :workspaceIds")
    List<WorkspaceMonitorCandidate> findMonitorCandidatesByWorkspaceIds(
            @Param("filter") SessionMonitorCandidateQuery filter,
            @Param("workspaceIds") List<UUID> workspaceIds,
            Pageable pageable);

    @Modifying
    @Query(value = """
            UPDATE nexum_session_bindings
               SET last_event_sequence = :sequence,
                   version = version + 1,
                   updated_at = CURRENT_TIMESTAMP
             WHERE platform_id = :platformId
               AND workspace_id = :workspaceId
               AND status = 'ACTIVE'
               AND last_event_sequence < :sequence
            """, nativeQuery = true)
    int advanceEventSequence(String platformId, UUID workspaceId, long sequence);

    /**
     * 仅在绑定仍指向预期 Runtime Session 时替换会话并重置事件游标。
     *
     * @param platformId 平台标识
     * @param workspaceId 工作区标识
     * @param expectedSessionId 恢复开始时观察到的旧 Session ID
     * @param replacementSessionId 新建的替代 Session ID
     * @return 成功替换的绑定数量
     * @author lvdaxianer@yeah.net
     * @date 2026-12-29
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE nexum_session_bindings
               SET session_id = :replacementSessionId,
                   last_event_sequence = 0,
                   version = version + 1,
                   updated_at = CURRENT_TIMESTAMP
             WHERE platform_id = :platformId
               AND workspace_id = :workspaceId
               AND status = 'ACTIVE'
               AND session_id = :expectedSessionId
            """, nativeQuery = true)
    int replaceRuntimeSessionIfCurrent(
            @Param("platformId") String platformId,
            @Param("workspaceId") UUID workspaceId,
            @Param("expectedSessionId") String expectedSessionId,
            @Param("replacementSessionId") String replacementSessionId);

    /**
     * 以用户版本条件写入工作区的个人 Skill 快照，不使用悲观写锁。
     *
     * @param platformId 平台标识
     * @param workspaceId 工作区标识
     * @param skillVersion 当前用户 Skill 版本
     * @param fingerprint Runtime 同步后的指纹
     * @param skillNames 已同步的 Skill 名称快照
     * @return 实际更新的行数
     */
    @Modifying
    @Query(value = """
            UPDATE nexum_session_bindings
               SET personal_skill_fingerprint = :fingerprint,
                   personal_skill_names = :skillNames,
                   personal_skill_version = :skillVersion,
                   version = version + 1,
                   updated_at = CURRENT_TIMESTAMP
             WHERE platform_id = :platformId
               AND workspace_id = :workspaceId
               AND status = 'ACTIVE'
               AND (personal_skill_version IS NULL
                    OR personal_skill_version <= :skillVersion)
            """, nativeQuery = true)
    int updatePersonalSkillSnapshot(
            @Param("platformId") String platformId,
            @Param("workspaceId") UUID workspaceId,
            @Param("skillVersion") long skillVersion,
            @Param("fingerprint") String fingerprint,
            @Param("skillNames") String skillNames);
}
