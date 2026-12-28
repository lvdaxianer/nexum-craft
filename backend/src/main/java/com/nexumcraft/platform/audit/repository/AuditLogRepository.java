package com.nexumcraft.platform.audit.repository;

import java.util.UUID;

import com.nexumcraft.platform.audit.domain.AuditLog;
import com.nexumcraft.platform.audit.domain.AuditType;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * 审计日志数据访问接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {
    /**
     * 按时间倒序查询平台范围内的审计记录。
     *
     * @param platformId 平台标识
     * @return 审计记录
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    List<AuditLog> findByPlatformIdOrderByCreatedAtDescIdDesc(String platformId);

    Page<AuditLog> findByPlatformIdOrderByCreatedAtDescIdDesc(
            String platformId, Pageable pageable);

    List<AuditLog> findByPlatformIdAndActorUserIdOrderByCreatedAtDescIdDesc(
            String platformId, UUID actorUserId);

    Page<AuditLog> findByPlatformIdAndActorUserIdOrderByCreatedAtDescIdDesc(
            String platformId, UUID actorUserId, Pageable pageable);

    /**
     * 按平台和条件分页检索审计记录，并关联操作者名称用于关键字筛选。
     *
     * @param platformId 平台标识
     * @param keyword 归一化关键字，可为空
     * @param result 结果编码，可为空
     * @param auditType 审计类型，可为空
     * @param pageable 有界分页参数
     * @return 审计记录分页
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @Query(value = "select a from AuditLog a left join PlatformUser u "
            + "on u.id = a.actorUserId and u.platformId = a.platformId "
            + "where a.platformId = :platformId "
            + "and (:keyword = '' or lower(coalesce(u.displayName, '')) like lower(concat('%', :keyword, '%')) "
            + "or lower(coalesce(u.username, '')) like lower(concat('%', :keyword, '%')) "
            + "or lower(a.action) like lower(concat('%', :keyword, '%')) "
            + "or lower(coalesce(a.actionLabel, '')) like lower(concat('%', :keyword, '%')) "
            + "or lower(coalesce(a.targetType, '')) like lower(concat('%', :keyword, '%')) "
            + "or lower(coalesce(a.targetTypeLabel, '')) like lower(concat('%', :keyword, '%')) "
            + "or lower(coalesce(a.targetId, '')) like lower(concat('%', :keyword, '%')) "
            + "or lower(coalesce(a.targetName, '')) like lower(concat('%', :keyword, '%')) "
            + "or lower(coalesce(a.actorAccount, '')) like lower(concat('%', :keyword, '%')) "
            + "or lower(coalesce(a.details, '')) like lower(concat('%', :keyword, '%'))) "
            + "and (:result = '' or a.result = :result) "
            + "and (:auditType is null or a.auditType = :auditType) "
            + "order by a.createdAt desc, a.id desc",
            countQuery = "select count(a) from AuditLog a left join PlatformUser u "
                    + "on u.id = a.actorUserId and u.platformId = a.platformId "
                    + "where a.platformId = :platformId "
                    + "and (:keyword = '' or lower(coalesce(u.displayName, '')) like lower(concat('%', :keyword, '%')) "
                    + "or lower(coalesce(u.username, '')) like lower(concat('%', :keyword, '%')) "
                    + "or lower(a.action) like lower(concat('%', :keyword, '%')) "
                    + "or lower(coalesce(a.actionLabel, '')) like lower(concat('%', :keyword, '%')) "
                    + "or lower(coalesce(a.targetType, '')) like lower(concat('%', :keyword, '%')) "
                    + "or lower(coalesce(a.targetTypeLabel, '')) like lower(concat('%', :keyword, '%')) "
                    + "or lower(coalesce(a.targetId, '')) like lower(concat('%', :keyword, '%')) "
                    + "or lower(coalesce(a.targetName, '')) like lower(concat('%', :keyword, '%')) "
                    + "or lower(coalesce(a.actorAccount, '')) like lower(concat('%', :keyword, '%')) "
                    + "or lower(coalesce(a.details, '')) like lower(concat('%', :keyword, '%'))) "
                    + "and (:result = '' or a.result = :result) "
                    + "and (:auditType is null or a.auditType = :auditType)")
    Page<AuditLog> search(
            @Param("platformId") String platformId,
            @Param("keyword") String keyword,
            @Param("result") String result,
            @Param("auditType") AuditType auditType,
            Pageable pageable);

    /**
     * 按平台和主键读取审计详情，防止跨平台主键越权。
     *
     * @param platformId 平台标识
     * @param id 审计记录主键
     * @return 审计记录
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    java.util.Optional<AuditLog> findByPlatformIdAndId(String platformId, UUID id);
}
