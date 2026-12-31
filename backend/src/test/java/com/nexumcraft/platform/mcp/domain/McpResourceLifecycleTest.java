package com.nexumcraft.platform.mcp.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * MCP 资源生命周期和全局启用边界测试。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
class McpResourceLifecycleTest {
    /** 审核通过会自动启用平台级 MCP。 */
    @Test
    void approveAutomaticallyEnablesGlobalResource() {
        McpResource resource = resource();

        resource.approve("reviewer");

        assertEquals(McpReviewStatus.APPROVED, resource.getReviewStatus());
        assertTrue(resource.isEnabled());
    }

    /** 待审核或驳回资源不能被手动启用。 */
    @Test
    void cannotEnablePendingOrRejectedResource() {
        McpResource resource = resource();

        assertThrows(McpDomainException.class, resource::enable);
        resource.reject("unsafe endpoint");
        assertFalse(resource.isEnabled());
        assertThrows(McpDomainException.class, resource::enable);
    }

    /** 过期锁版本必须拒绝变更，避免审核结果被覆盖。 */
    @Test
    void rejectsStaleResourceLockVersion() {
        McpResource resource = resource();

        assertThrows(McpDomainException.class, () -> resource.ensureLockVersion(1));
    }

    /**
     * 重新上传已逻辑删除的资源时恢复资源并回到待审核状态。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-31
     */
    @Test
    void restoresDeletedResourceWhenSwitchingToPendingVersion() {
        McpResource resource = resource();

        resource.approve("reviewer");
        resource.disable();
        resource.delete();
        assertTrue(resource.isDeleted());

        resource.switchToPendingVersion(2);

        assertFalse(resource.isDeleted());
        assertEquals(McpReviewStatus.PENDING, resource.getReviewStatus());
        assertFalse(resource.isEnabled());
        assertEquals(2, resource.getCurrentVersion());
    }

    /**
     * 创建资源时统一名称的首尾空白和规范化值。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-31
     */
    @Test
    void normalizesResourceNameBeforePersistence() {
        McpConfig config = new McpConfig("  Browser Control  ", "browser tools",
                McpTransportType.HTTP, "https://example.com/mcp", Map.of(), "",
                java.util.List.of(), "", Map.of());

        McpResource resource = McpResource.create("platform-a",
                new McpResourceDraft(config, "browser.json", "application/json", 10,
                        "sha-browser", "{}"));

        assertEquals("Browser Control", resource.getName());
        assertEquals("browser control", resource.getNormalizedName());
    }

    private McpResource resource() {
        McpConfig config = new McpConfig("weather", "weather tools", McpTransportType.HTTP,
                "https://example.com/mcp", Map.of(), "", java.util.List.of(), "", Map.of());
        McpResourceDraft draft = new McpResourceDraft(config, "mcp.json", "application/json",
                10, "sha", "{}");
        return McpResource.create("platform-a", draft);
    }
}
