package com.nexumcraft.platform.mcp.repository;

import com.nexumcraft.platform.mcp.domain.McpPlatformRevision;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * MCP 平台修订号持久化端口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
public interface McpPlatformRevisionRepository extends JpaRepository<McpPlatformRevision, UUID> {
    /** 按平台读取修订号。 */
    Optional<McpPlatformRevision> findByPlatformId(String platformId);
}
