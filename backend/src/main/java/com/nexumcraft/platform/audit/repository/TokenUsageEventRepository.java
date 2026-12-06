package com.nexumcraft.platform.audit.repository;

import com.nexumcraft.platform.audit.domain.TokenUsageEvent;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Token 用量明细持久化接口。 */
public interface TokenUsageEventRepository extends JpaRepository<TokenUsageEvent, UUID> {
    /**
     * 按平台和 Runtime 事件幂等键查询明细。
     *
     * @param platformId 平台标识
     * @param eventId Hook 事件标识
     * @param runId Runtime 运行标识
     * @return 已存在的明细
     */
    Optional<TokenUsageEvent> findByPlatformIdAndEventIdAndRunId(
            String platformId, String eventId, String runId);

    /** 查询当前时间窗口内按项目汇总的 Token 用量。 */
    @Query("""
            select e.projectId as projectId,
                   coalesce(sum(e.promptTokens), 0) as promptTokens,
                   coalesce(sum(e.completionTokens), 0) as completionTokens,
                   coalesce(sum(e.contextTokens), 0) as contextTokens,
                   coalesce(sum(e.totalTokens), 0) as totalTokens,
                   coalesce(sum(e.modelCalls), 0) as modelCalls,
                   count(e.id) as eventCount
            from TokenUsageEvent e
            where e.platformId = :platformId
              and e.occurredAt >= :from
              and e.occurredAt < :to
              and e.userId = :userId
              and (:projectId is null or e.projectId = :projectId)
              and (:workspaceId is null or e.workspaceId = :workspaceId)
            group by e.projectId
            order by coalesce(sum(e.totalTokens), 0) desc, e.projectId asc
            """)
    java.util.List<ProjectUsageAggregate> aggregateByProject(
            @Param("platformId") String platformId,
            @Param("userId") UUID userId,
            @Param("from") java.time.Instant from,
            @Param("to") java.time.Instant to,
            @Param("projectId") UUID projectId,
            @Param("workspaceId") UUID workspaceId,
            Pageable pageable);

    /** 统计当前时间窗口内符合筛选条件的项目数量。 */
    @Query("""
            select count(distinct e.projectId)
            from TokenUsageEvent e
            where e.platformId = :platformId
              and e.occurredAt >= :from
              and e.occurredAt < :to
              and e.userId = :userId
              and (:projectId is null or e.projectId = :projectId)
              and (:workspaceId is null or e.workspaceId = :workspaceId)
            """)
    long countProjects(
            @Param("platformId") String platformId,
            @Param("userId") UUID userId,
            @Param("from") java.time.Instant from,
            @Param("to") java.time.Instant to,
            @Param("projectId") UUID projectId,
            @Param("workspaceId") UUID workspaceId);

    /** 统计当前用户在时间窗口内的总用量。 */
    @Query("""
            select coalesce(sum(e.promptTokens), 0) as promptTokens,
                   coalesce(sum(e.completionTokens), 0) as completionTokens,
                   coalesce(sum(e.contextTokens), 0) as contextTokens,
                   coalesce(sum(e.totalTokens), 0) as totalTokens,
                   coalesce(sum(e.modelCalls), 0) as modelCalls,
                   count(e.id) as eventCount
            from TokenUsageEvent e
            where e.platformId = :platformId
              and e.occurredAt >= :from
              and e.occurredAt < :to
              and e.userId = :userId
              and (:projectId is null or e.projectId = :projectId)
              and (:workspaceId is null or e.workspaceId = :workspaceId)
            """)
    UsageAggregate aggregate(
            @Param("platformId") String platformId,
            @Param("userId") UUID userId,
            @Param("from") java.time.Instant from,
            @Param("to") java.time.Instant to,
            @Param("projectId") UUID projectId,
            @Param("workspaceId") UUID workspaceId);

    /** 项目聚合查询投影。 */
    interface ProjectUsageAggregate extends UsageAggregate {
        UUID getProjectId();
    }

    /** 通用 Token 用量聚合查询投影。 */
    interface UsageAggregate {
        Long getPromptTokens();
        Long getCompletionTokens();
        Long getContextTokens();
        Long getTotalTokens();
        Long getModelCalls();
        Long getEventCount();
    }
}
