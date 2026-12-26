package com.nexumcraft.platform.auth.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.nexumcraft.platform.organization.security.MenuPermissionCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

/**
 * 验证会话监控接口在菜单权限注册表与授权管理器中的准入边界。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
class SessionMonitorAuthorizationTest {
    private static final String MONITOR_PATH = "/api/v1/session-monitors";
    private final ApiAuthorizationPolicyRegistry registry = new ApiAuthorizationPolicyRegistry();
    private final ApiAuthorizationManager manager = new ApiAuthorizationManager(registry);

    /**
     * 只有会话菜单权限的用户可以读取监控接口。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void allowsUserWithSessionsMenuPermission() {
        assertThat(isGranted(authenticationWithAuthority(MenuPermissionCatalog.SESSIONS))).isTrue();
    }

    /**
     * 只有项目菜单权限的用户同样可以读取监控接口。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void allowsUserWithProjectsMenuPermissionOnly() {
        assertThat(isGranted(authenticationWithAuthority(MenuPermissionCatalog.PROJECTS))).isTrue();
    }

    /**
     * 两种菜单权限都缺失时拒绝访问。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void deniesUserWithoutRelevantMenuPermissions() {
        assertThat(isGranted(authenticationWithAuthority("menu:audit"))).isFalse();
    }

    /**
     * 匿名身份和未认证身份均被拒绝。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void deniesAnonymousAndUnauthenticatedCallers() {
        var anonymous = new AnonymousAuthenticationToken(
                "key", "anon", List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS")));
        var unauthenticated = new UsernamePasswordAuthenticationToken("user", "password");
        assertThat(isGranted(anonymous)).isFalse();
        assertThat(isGranted(unauthenticated)).isFalse();
    }

    /**
     * POST 等非 GET 方法不命中本只读策略。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void restrictsMonitorPolicyToHttpGet() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", MONITOR_PATH);
        assertThat(registry.find(request)).isEmpty();
    }

    /**
     * 执行 GET 请求授权判断。
     *
     * @param authentication 待评估认证对象
     * @return 是否授权通过
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private boolean isGranted(Authentication authentication) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", MONITOR_PATH);
        RequestAuthorizationContext context = new RequestAuthorizationContext(request);
        return manager.check(() -> authentication, context).isGranted();
    }

    /**
     * 构造带指定权限的已认证身份。
     *
     * @param authorityCode 权限编码
     * @return 已认证身份
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private Authentication authenticationWithAuthority(String authorityCode) {
        return new UsernamePasswordAuthenticationToken(
                "user", null, List.of(new SimpleGrantedAuthority(authorityCode)));
    }
}
