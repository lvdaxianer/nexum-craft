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
     * 根目录健康接口应使用仅认证策略，不依赖平台设置菜单。
     */
    @Test
    void shouldResolveRootStatusAsAuthenticatedOnlyPolicy() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/platform/root-status");

        assertThat(registry.find(request)).get()
                .extracting(ApiAuthorizationPolicy::menuPermissionCodes)
                .isEqualTo(java.util.Set.of());
    }

    /**
     * Git 凭据个人接口应使用仅认证策略，不依赖平台菜单权限。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-25
     */
    @Test
    void shouldResolveGitCredentialPolicyAsAuthenticatedOnlyPolicy() {
        MockHttpServletRequest request = new MockHttpServletRequest(
                "GET", "/api/v1/account/git-credentials");
        MockHttpServletRequest copyRequest = new MockHttpServletRequest(
                "POST", "/api/v1/account/git-credentials/018f2a6e-6a26-7b6e-8c50-5b1b3e65c9f0/secret/copy");
        MockHttpServletRequest identityRequest = new MockHttpServletRequest(
                "PUT", "/api/v1/account/git-identity");

        assertThat(registry.find(request)).get()
                .extracting(ApiAuthorizationPolicy::menuPermissionCodes)
                .isEqualTo(java.util.Set.of());
        assertThat(registry.find(copyRequest)).get()
                .extracting(ApiAuthorizationPolicy::menuPermissionCodes)
                .isEqualTo(java.util.Set.of());
        assertThat(registry.find(identityRequest)).get()
                .extracting(ApiAuthorizationPolicy::menuPermissionCodes)
                .isEqualTo(java.util.Set.of());
    }

    /** 项目创建所需的资源选项读取使用项目菜单，不要求进入资源广场。 */
    @Test
    void shouldResolveProjectScopedResourceOptionPolicies() {
        assertThat(registry.find(new MockHttpServletRequest("GET", "/api/v1/prompts/options"))).get()
                .extracting(ApiAuthorizationPolicy::menuPermissionCodes)
                .isEqualTo(java.util.Set.of(
                        MenuPermissionCatalog.PROJECTS, MenuPermissionCatalog.PROMPTS));
        assertThat(registry.find(new MockHttpServletRequest("GET", "/api/v1/skills/options"))).get()
                .extracting(ApiAuthorizationPolicy::menuPermissionCodes)
                .isEqualTo(java.util.Set.of(
                        MenuPermissionCatalog.PROJECTS, MenuPermissionCatalog.SKILLS));
        assertThat(registry.find(new MockHttpServletRequest("GET", "/api/v1/scenario-templates/options"))).get()
                .extracting(ApiAuthorizationPolicy::menuPermissionCodes)
                .isEqualTo(java.util.Set.of(
                        MenuPermissionCatalog.PROJECTS, MenuPermissionCatalog.SCENARIO_TEMPLATES));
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
