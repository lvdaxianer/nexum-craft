package com.nexumcraft.platform.mcp.domain;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

/**
 * 平台 MCP 全局配置修订号。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
@Entity
@Table(name = "mcp_platform_revisions", uniqueConstraints = {
        @UniqueConstraint(name = "uk_mcp_platform_revisions_platform", columnNames = "platform_id")
})
public class McpPlatformRevision extends BasePlatformEntity {
    @Column(nullable = false)
    private long revision;
    @Version
    @Column(name = "lock_version", nullable = false)
    private Long lockVersion;

    protected McpPlatformRevision() { super(); }

    /**
     * 创建平台初始修订号。
     *
     * @param platformId 平台标识
     * @return 初始修订记录
     */
    public static McpPlatformRevision create(String platformId) {
        McpPlatformRevision state = new McpPlatformRevision(platformId);
        state.revision = 0L;
        state.lockVersion = 0L;
        return state;
    }

    private McpPlatformRevision(String platformId) { super(platformId); }

    /**
     * 推进平台修订号。
     *
     * @return 新修订号
     */
    public long advance() { return ++revision; }

    public long getRevision() { return revision; }
}
