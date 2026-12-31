package com.nexumcraft.platform.mcp.repository;

import com.nexumcraft.platform.mcp.domain.McpResourceVersion;
import com.nexumcraft.platform.mcp.domain.McpReviewStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * MCP 不可变版本持久化端口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
public interface McpResourceVersionRepository extends JpaRepository<McpResourceVersion, UUID> {
    /** 按资源和版本读取配置。 */
    Optional<McpResourceVersion> findByResourceIdAndVersion(UUID resourceId, long version);

    /** 返回资源的最大版本号。 */
    long countByResourceId(UUID resourceId);

    /** 查询资源的版本历史。 */
    List<McpResourceVersion> findByResourceIdOrderByVersionDesc(UUID resourceId);

    /** 一次批量读取平台所有 APPROVED、enabled、current 配置。 */
    @org.springframework.data.jpa.repository.Query("""
            select version from McpResourceVersion version
            where version.platformId = :platformId
              and version.reviewStatus = :status
              and version.current = true
              and version.resource.reviewStatus = :status
              and version.resource.enabled = true
              and version.resource.deleted = false
              and version.version = version.resource.currentVersion
            order by version.resource.id asc
            """)
    List<McpResourceVersion> findActiveCurrent(String platformId, McpReviewStatus status);
}
