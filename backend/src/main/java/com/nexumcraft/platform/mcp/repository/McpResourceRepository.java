package com.nexumcraft.platform.mcp.repository;

import com.nexumcraft.platform.mcp.domain.McpResource;
import com.nexumcraft.platform.mcp.domain.McpReviewStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;

/**
 * MCP 逻辑资源持久化端口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
public interface McpResourceRepository extends JpaRepository<McpResource, UUID> {
    /** 按平台、状态和关键字分页查询 MCP。 */
    @Query("""
            select resource from McpResource resource
            where resource.platformId = :platformId
              and resource.deleted = false
              and (:status is null or resource.reviewStatus = :status)
              and (:keyword = '' or lower(resource.name) like concat('%', :keyword, '%'))
            order by resource.id desc
            """)
    Page<McpResource> search(String platformId, McpReviewStatus status,
                             String keyword, Pageable pageable);

    /** 按平台读取未删除资源。 */
    Optional<McpResource> findByPlatformIdAndIdAndDeletedFalse(String platformId, UUID id);

    /** 按平台和名称锁定资源，防止重复版本竞争。 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select resource from McpResource resource
            where resource.platformId = :platformId
              and resource.normalizedName = :normalizedName
              and resource.deleted = false
            """)
    Optional<McpResource> findByPlatformIdAndNormalizedNameForUpdate(
            String platformId, String normalizedName);

    /** 按平台和主键锁定资源。 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select resource from McpResource resource
            where resource.platformId = :platformId
              and resource.id = :id
              and resource.deleted = false
            """)
    Optional<McpResource> findByPlatformIdAndIdForUpdate(String platformId, UUID id);

    /** 查询平台当前有效的 MCP 资源。 */
    List<McpResource> findByPlatformIdAndReviewStatusAndEnabledTrueAndDeletedFalse(
            String platformId, McpReviewStatus status);

    /** 批量读取平台内的资源，避免跨平台 ID 访问。 */
    List<McpResource> findByPlatformIdAndIdInAndDeletedFalse(String platformId, Collection<UUID> ids);
}
