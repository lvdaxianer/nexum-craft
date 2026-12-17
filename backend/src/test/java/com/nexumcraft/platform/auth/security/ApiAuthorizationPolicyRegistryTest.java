package com.nexumcraft.platform.auth.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.nexumcraft.platform.organization.security.MenuPermissionCatalog;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

/**
 * 验证集中式 API 策略按方法和路径匹配，并对未知路径保持空结果。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
class ApiAuthorizationPolicyRegistryTest {
    private final ApiAuthorizationPolicyRegistry registry = new ApiAuthorizationPolicyRegistry();

    /**
     * 已注册的菜单接口应返回固定叶子菜单策略。
     */
    @Test
    void shouldResolveRegisteredMenuPolicy() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/audit/token-usage");

        assertThat(registry.find(request)).get()
                .extracting(ApiAuthorizationPolicy::menuPermissionCodes)
                .isEqualTo(java.util.Set.of(MenuPermissionCatalog.TOKEN_USAGE));
    }

    /**
     * 交付接口应复用项目叶子菜单策略。
     */
    @Test
    void shouldResolveDeliveryPolicyAsProjectMenu() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/deliveries/1/artifacts");

        assertThat(registry.find(request)).get()
                .extracting(ApiAuthorizationPolicy::menuPermissionCodes)
                .isEqualTo(java.util.Set.of(MenuPermissionCatalog.PROJECTS));
    }

    /**
     * 未注册的受保护接口不得被策略注册表默认为可访问。
     */
    @Test
    void shouldNotResolveUnknownProtectedApi() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/not-registered");

        assertThat(registry.find(request)).isEmpty();
    }
}
