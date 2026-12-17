package com.nexumcraft.platform.auth.security;

import java.util.Set;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpMethod;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;

/**
 * 单条 API 菜单与操作权限策略。
 *
 * @param method HTTP 方法，null 表示全部方法
 * @param pathPattern API 路径模式
 * @param menuPermissionCodes 允许访问的叶子菜单权限编码，任一命中即可；为空表示仅要求已认证
 * @param operationPermissionCodes 允许访问的操作权限编码，任一命中即可
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
public record ApiAuthorizationPolicy(
        HttpMethod method,
        String pathPattern,
        Set<String> menuPermissionCodes,
        Set<String> operationPermissionCodes) {
    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    /**
     * 规范化策略集合并拒绝无效路径。
     */
    public ApiAuthorizationPolicy {
        if (!StringUtils.hasText(pathPattern) || !pathPattern.startsWith("/api/v1/")) {
            throw new IllegalArgumentException("API authorization path must be under /api/v1/");
        }
        menuPermissionCodes = menuPermissionCodes == null ? Set.of()
                : Set.copyOf(menuPermissionCodes);
        operationPermissionCodes = operationPermissionCodes == null ? Set.of()
                : Set.copyOf(operationPermissionCodes);
        if (menuPermissionCodes.isEmpty() && !operationPermissionCodes.isEmpty()) {
            throw new IllegalArgumentException(
                    "Authenticated-only API authorization policy cannot declare an operation");
        }
    }

    /**
     * 判断请求是否命中当前路径策略。
     *
     * @param request HTTP 请求
     * @return 是否命中
     */
    public boolean matches(HttpServletRequest request) {
        return (method == null || method.matches(request.getMethod()))
                && PATH_MATCHER.match(pathPattern, requestPath(request));
    }

    /**
     * 返回请求路径，移除应用上下文路径以保持策略编码稳定。
     *
     * @param request HTTP 请求
     * @return API 路径
     */
    private String requestPath(HttpServletRequest request) {
        String contextPath = request.getContextPath();
        String requestUri = request.getRequestURI();
        return contextPath == null || contextPath.isEmpty()
                ? requestUri
                : requestUri.substring(contextPath.length());
    }
}
