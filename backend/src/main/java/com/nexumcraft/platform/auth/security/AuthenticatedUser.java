package com.nexumcraft.platform.auth.security;

import java.util.UUID;

import java.security.Principal;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

/**
 * 已认证用户的安全上下文主体，不包含密码或会话令牌。
 *
 * @param id 用户主键
 * @param platformId 平台标识
 * @param username 登录名
 * @param roleCodes 角色编码
 * @param permissionCodes 权限编码
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public record AuthenticatedUser(
        UUID id,
        String platformId,
        String username,
        Set<String> roleCodes,
        Set<String> permissionCodes) implements Principal {
    /**
     * 规范化角色和权限集合。
     *
     * @param id 用户主键
     * @param platformId 平台标识
     * @param username 登录名
     * @param roleCodes 角色编码
     * @param permissionCodes 权限编码
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public AuthenticatedUser {
        roleCodes = roleCodes == null ? Set.of() : Set.copyOf(roleCodes);
        permissionCodes = permissionCodes == null ? Set.of() : Set.copyOf(permissionCodes);
    }

    /**
     * 判断当前主体是否为平台内置管理员。
     *
     * @return 平台管理员返回 true
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    public boolean isPlatformAdmin() {
        return roleCodes.contains("platform-admin");
    }

    /**
     * 返回当前主体的稳定权限集合。
     *
     * @return 角色和权限 authority
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public List<String> authorities() {
        return java.util.stream.Stream.concat(
                        roleCodes.stream().map(code -> "ROLE_" + code.toUpperCase(Locale.ROOT)),
                        permissionCodes.stream())
                .toList();
    }

    /**
     * 返回 Spring Security 使用的权限对象集合。
     *
     * @return Spring Security 权限集合
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public List<? extends GrantedAuthority> getAuthorities() {
        return authorities().stream().map(SimpleGrantedAuthority::new).toList();
    }

    /**
     * 返回主体名称。
     *
     * @return 登录名
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Override
    public String getName() {
        return username;
    }
}
