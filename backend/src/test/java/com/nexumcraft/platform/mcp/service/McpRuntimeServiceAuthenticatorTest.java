package com.nexumcraft.platform.mcp.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nexumcraft.platform.mcp.domain.McpDomainException;
import org.junit.jupiter.api.Test;

/**
 * 验证 Runtime MCP 内部接口的服务令牌和平台范围边界。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
class McpRuntimeServiceAuthenticatorTest {
    private final McpRuntimeServiceAuthenticator authenticator =
            new McpRuntimeServiceAuthenticator("runtime-token", "company-demo");

    /** 有效的 Runtime 服务令牌和平台范围应通过鉴权。 */
    @Test
    void acceptsTheConfiguredRuntimeTokenForTheConfiguredPlatform() {
        assertThat(authenticator.authenticate("Bearer runtime-token", "company-demo"))
                .isEqualTo("company-demo");
    }

    /** 缺失或错误的 Runtime 服务令牌应统一返回未授权错误。 */
    @Test
    void rejectsMissingOrWrongRuntimeToken() {
        assertThatThrownBy(() -> authenticator.authenticate(null, "company-demo"))
                .isInstanceOf(McpDomainException.class)
                .extracting("errorCode")
                .isEqualTo(com.nexumcraft.platform.common.api.ApiErrorCode.UNAUTHORIZED);
        assertThatThrownBy(() -> authenticator.authenticate("Bearer wrong-token", "company-demo"))
                .isInstanceOf(McpDomainException.class)
                .extracting("errorCode")
                .isEqualTo(com.nexumcraft.platform.common.api.ApiErrorCode.UNAUTHORIZED);
    }

    /** 与 Backend 配置不一致的平台范围应返回禁止访问错误。 */
    @Test
    void rejectsAPlatformScopeDifferentFromTheConfiguredPlatform() {
        assertThatThrownBy(() -> authenticator.authenticate("Bearer runtime-token", "other-platform"))
                .isInstanceOf(McpDomainException.class)
                .extracting("errorCode")
                .isEqualTo(com.nexumcraft.platform.common.api.ApiErrorCode.FORBIDDEN);
    }
}
