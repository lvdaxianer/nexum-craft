package com.nexumcraft.platform.auth.security;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.nexumcraft.platform.organization.security.MenuPermissionCatalog;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;

/**
 * 受保护 API 的集中式菜单权限策略注册表。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
@Component
public class ApiAuthorizationPolicyRegistry {
    private static final List<ApiAuthorizationPolicy> POLICIES = List.of(
            policy(null, "/api/v1/dashboard/**", MenuPermissionCatalog.DASHBOARD),
            policy(null, "/api/v1/projects/**", MenuPermissionCatalog.PROJECTS),
            policy(null, "/api/v1/sessions/**", MenuPermissionCatalog.SESSIONS),
            policy(null, "/api/v1/session-tags/**", MenuPermissionCatalog.SESSIONS),
            new ApiAuthorizationPolicy(HttpMethod.GET, "/api/v1/session-monitors",
                    Set.of(MenuPermissionCatalog.SESSIONS, MenuPermissionCatalog.PROJECTS), Set.of()),
            policy(null, "/api/v1/workspaces/**", MenuPermissionCatalog.PROJECTS),
            policy(null, "/api/v1/organization/departments", MenuPermissionCatalog.DEPARTMENTS,
                    "platform:user:manage"),
            policy(null, "/api/v1/organization/users", MenuPermissionCatalog.USERS,
                    "platform:user:manage"),
            policy(null, "/api/v1/organization/roles/**", MenuPermissionCatalog.ROLES,
                    "platform:user:manage"),
            policy(null, "/api/v1/organization/permissions", MenuPermissionCatalog.ROLES,
                    "platform:user:manage"),
            policy(null, "/api/v1/admin/departments/**", MenuPermissionCatalog.DEPARTMENTS,
                    "platform:user:manage"),
            policy(null, "/api/v1/admin/users/**", MenuPermissionCatalog.USERS,
                    "platform:user:manage"),
            policy(null, "/api/v1/admin/roles/**", MenuPermissionCatalog.ROLES,
                    "platform:user:manage"),
            policy(null, "/api/v1/admin/security-probe", MenuPermissionCatalog.USERS,
                    "platform:user:manage"),
            policy(null, "/api/v1/models/**", MenuPermissionCatalog.MODELS,
                    "platform:user:manage"),
            policy(HttpMethod.GET, "/api/v1/mcps", MenuPermissionCatalog.MCP,
                    "platform:mcp:read", "platform:mcp:manage", "platform:user:manage"),
            policy(null, "/api/v1/mcps/**", MenuPermissionCatalog.MCP,
                    "platform:mcp:manage", "platform:user:manage"),
            authenticatedOnly(HttpMethod.GET, "/api/v1/runtime/mcps/active"),
            optionReadPolicy("/api/v1/skills/options", MenuPermissionCatalog.SKILLS),
            policy(HttpMethod.GET, "/api/v1/skills/mine/**", MenuPermissionCatalog.SKILLS,
                    "platform:skill:read", "platform:skill:manage", "platform:user:manage"),
            policy(null, "/api/v1/skills/mine/**", MenuPermissionCatalog.SKILLS,
                    "platform:skill:read", "platform:skill:manage", "platform:user:manage"),
            policy(HttpMethod.GET, "/api/v1/skills/**", MenuPermissionCatalog.SKILLS,
                    "platform:skill:read", "platform:skill:manage", "platform:user:manage"),
            policy(null, "/api/v1/skills/**", MenuPermissionCatalog.SKILLS,
                    "platform:skill:manage", "platform:user:manage"),
            optionReadPolicy("/api/v1/prompts/options", MenuPermissionCatalog.PROMPTS),
            policy(HttpMethod.GET, "/api/v1/prompts/**", MenuPermissionCatalog.PROMPTS,
                    "platform:skill:read", "platform:skill:manage", "platform:user:manage"),
            policy(null, "/api/v1/prompts/**", MenuPermissionCatalog.PROMPTS,
                    "platform:skill:manage", "platform:user:manage"),
            optionReadPolicy("/api/v1/scenario-templates/options", MenuPermissionCatalog.SCENARIO_TEMPLATES),
            policy(HttpMethod.GET, "/api/v1/scenario-templates/**",
                    MenuPermissionCatalog.SCENARIO_TEMPLATES,
                    "platform:skill:read", "platform:skill:manage", "platform:user:manage"),
            policy(null, "/api/v1/scenario-templates/**",
                    MenuPermissionCatalog.SCENARIO_TEMPLATES,
                    "platform:skill:manage", "platform:user:manage"),
            policy(null, "/api/v1/audit/logs/**", MenuPermissionCatalog.AUDIT_LOGS,
                    "platform:user:manage"),
            policy(null, "/api/v1/audit/token-usage", MenuPermissionCatalog.TOKEN_USAGE),
            policy(HttpMethod.GET, "/api/v1/platform/settings", MenuPermissionCatalog.SETTINGS),
            policy(null, "/api/v1/platform/settings", MenuPermissionCatalog.SETTINGS,
                    "platform:user:manage"),
            authenticatedOnly(HttpMethod.GET, "/api/v1/platform/root-status"),
            authenticatedOnly(null, "/api/v1/account/git-credentials/**"),
            authenticatedOnly(null, "/api/v1/account/git-identity/**"),
            policy(null, "/api/v1/deliveries/**", MenuPermissionCatalog.PROJECTS));

    /**
     * 创建一条菜单与操作权限策略。
     *
     * @param method HTTP 方法，null 表示全部方法
     * @param pathPattern API 路径模式
     * @param menuPermission 菜单权限编码
     * @param operations 操作权限编码
     * @return API 授权策略
     */
    private static ApiAuthorizationPolicy policy(
            HttpMethod method, String pathPattern, String menuPermission, String... operations) {
        return new ApiAuthorizationPolicy(
                method,
                pathPattern,
                Set.of(menuPermission),
                Set.of(operations));
    }

    /**
     * 创建项目创建页使用的只读资源选项策略。
     *
     * @param pathPattern 选项接口路径
     * @param marketplaceMenuPermission 对应资源广场菜单权限
     * @return 项目菜单或资源广场菜单可读取的策略
     */
    private static ApiAuthorizationPolicy optionReadPolicy(
            String pathPattern, String marketplaceMenuPermission) {
        return new ApiAuthorizationPolicy(
                HttpMethod.GET,
                pathPattern,
                Set.of(MenuPermissionCatalog.PROJECTS, marketplaceMenuPermission),
                Set.of());
    }

    /**
     * 创建只要求已认证身份的非敏感平台状态策略。
     *
     * @param method HTTP 方法
     * @param pathPattern API 路径模式
     * @return 仅认证策略
     * @author lvdaxianer@yeah.net
     * @date 2026-12-18
     */
    private static ApiAuthorizationPolicy authenticatedOnly(
            HttpMethod method, String pathPattern) {
        return new ApiAuthorizationPolicy(method, pathPattern, Set.of(), Set.of());
    }

    /**
     * 按请求方法和路径查找策略，未命中时返回空结果。
     *
     * @param request HTTP 请求
     * @return 命中的策略
     */
    public Optional<ApiAuthorizationPolicy> find(HttpServletRequest request) {
        return POLICIES.stream().filter(policy -> policy.matches(request)).findFirst();
    }

    /**
     * 返回只读策略快照，供覆盖率审计使用。
     *
     * @return API 策略列表
     */
    public List<ApiAuthorizationPolicy> policies() {
        return POLICIES;
    }
}
