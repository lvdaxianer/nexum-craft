package com.nexumcraft.platform.auth.security;

import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.stereotype.Component;

/**
 * 集中执行 API 菜单与操作权限策略，未命中策略时默认拒绝。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
@Component
public class ApiAuthorizationManager
        implements AuthorizationManager<RequestAuthorizationContext> {
    private static final String SUPER_ADMIN_AUTHORITY = "ROLE_PLATFORM-ADMIN";
    private final ApiAuthorizationPolicyRegistry policyRegistry;

    /**
     * 创建 API 授权管理器。
     *
     * @param policyRegistry API 策略注册表
     */
    public ApiAuthorizationManager(ApiAuthorizationPolicyRegistry policyRegistry) {
        this.policyRegistry = policyRegistry;
    }

    /**
     * 对受保护 API 执行 fail-closed 授权判断。
     *
     * @param authentication 当前认证
     * @param context 请求授权上下文
     * @return 授权结果
     */
    @Override
    public AuthorizationDecision check(
            Supplier<Authentication> authentication,
            RequestAuthorizationContext context) {
        Authentication current = authentication.get();
        if (current == null || !current.isAuthenticated()
                || current instanceof AnonymousAuthenticationToken) {
            return new AuthorizationDecision(false);
        }
        return policyRegistry.find(context.getRequest())
                .map(policy -> new AuthorizationDecision(isAllowed(current, policy)))
                .orElseGet(() -> new AuthorizationDecision(false));
    }

    /**
     * 判断认证主体是否同时满足菜单和操作权限。
     *
     * @param authentication 当前认证主体
     * @param policy 命中的 API 策略
     * @return 是否允许访问
     */
    private boolean isAllowed(Authentication authentication, ApiAuthorizationPolicy policy) {
        Set<String> authorityCodes = authentication.getAuthorities().stream()
                .map(authority -> authority.getAuthority())
                .collect(Collectors.toUnmodifiableSet());
        if (authorityCodes.contains(SUPER_ADMIN_AUTHORITY)) {
            return true;
        }
        if (policy.menuPermissionCodes().isEmpty()) {
            // 空菜单策略只允许已通过认证的请求访问非敏感平台健康状态。
            return true;
        }
        boolean hasMenuPermission = policy.menuPermissionCodes().stream()
                .anyMatch(authorityCodes::contains);
        if (!hasMenuPermission) {
            return false;
        }
        return policy.operationPermissionCodes().isEmpty()
                || policy.operationPermissionCodes().stream().anyMatch(
                        authorityCodes::contains);
    }
}
