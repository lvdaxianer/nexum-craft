package com.nexumcraft.platform.mcp.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.common.api.ApiResponse;
import com.nexumcraft.platform.mcp.service.McpManagementService;
import com.nexumcraft.platform.mcp.service.McpRuntimeServiceAuthenticator;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 验证 Runtime MCP active-config Controller 使用内部服务鉴权。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
class McpRuntimeConfigControllerTest {
    /** 鉴权通过后才委托服务读取当前平台的 active-config。 */
    @Test
    void delegatesActiveConfigOnlyAfterAuthenticatingRuntimeScope() {
        McpManagementService service = mock(McpManagementService.class);
        McpRuntimeServiceAuthenticator authenticator =
                new McpRuntimeServiceAuthenticator("runtime-token", "company-demo");
        McpActiveConfigResponse expected = new McpActiveConfigResponse("company-demo", 3, List.of());
        when(service.activeConfig("company-demo")).thenReturn(expected);
        McpRuntimeConfigController controller = new McpRuntimeConfigController(service, authenticator);

        ApiResponse<McpActiveConfigResponse> response = controller.active(
                "Bearer runtime-token", "company-demo");

        assertThat(response.data()).isSameAs(expected);
        verify(service).activeConfig("company-demo");
    }
}
