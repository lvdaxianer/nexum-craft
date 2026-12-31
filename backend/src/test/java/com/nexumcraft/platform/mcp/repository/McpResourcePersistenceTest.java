package com.nexumcraft.platform.mcp.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.nexumcraft.platform.mcp.domain.McpConfig;
import com.nexumcraft.platform.mcp.domain.McpResource;
import com.nexumcraft.platform.mcp.domain.McpResourceDraft;
import com.nexumcraft.platform.mcp.domain.McpTransportType;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * 验证 MCP 资源名称索引与软删除恢复查询边界。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
@DataJpaTest
@ActiveProfiles("test")
class McpResourcePersistenceTest {
    @Autowired
    private McpResourceRepository repository;

    /**
     * 同名查询必须能锁定已逻辑删除资源，供重新上传恢复。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-31
     */
    @Test
    void findsDeletedResourceForReuploadRecovery() {
        McpResource resource = repository.saveAndFlush(McpResource.create(
                "platform-a", draft("Browser Control")));
        resource.approve("reviewer");
        resource.disable();
        resource.delete();
        repository.saveAndFlush(resource);

        assertThat(repository.findByPlatformIdAndNormalizedNameForUpdate(
                "platform-a", "browser control"))
                .get()
                .extracting(McpResource::isDeleted)
                .isEqualTo(true);
    }

    /**
     * 逻辑删除后允许同平台重新创建同名 MCP 资源。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-31
     */
    @Test
    void allowsSameNameAfterLogicalDelete() {
        McpResource deleted = repository.saveAndFlush(McpResource.create(
                "platform-a", draft("Browser Control")));
        deleted.delete();
        repository.saveAndFlush(deleted);

        McpResource replacement = repository.saveAndFlush(McpResource.create(
                "platform-a", draft("Browser Control")));

        assertThat(replacement.isDeleted()).isFalse();
        assertThat(repository.count()).isEqualTo(2);
    }

    /**
     * 创建用于持久化测试的浏览器 MCP 配置草稿。
     *
     * @param name MCP 名称
     * @return MCP 配置草稿
     * @author lvdaxianer@yeah.net
     * @date 2026-12-31
     */
    private McpResourceDraft draft(String name) {
        McpConfig config = new McpConfig(name, "browser tools", McpTransportType.HTTP,
                "https://example.com/mcp", Map.of(), "", List.of(), "", Map.of());
        return new McpResourceDraft(config, "browser.json", "application/json", 10,
                "sha-browser", "{}");
    }
}
