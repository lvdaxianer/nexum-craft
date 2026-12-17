package com.nexumcraft.platform.organization.web;

import java.util.UUID;

/**
 * 组织角色目录响应。
 *
 * @param id 角色主键
 * @param code 角色编码
 * @param name 角色名称
 * @param description 角色描述
 * @param builtIn 是否为内置角色
 * @param scope 角色作用域，内置角色为“平台级”，自定义角色为“组织级”
 * @param permissionCount 当前角色权限数量
 * @param memberCount 当前角色成员数量
 * @param accent 前端展示色，按是否内置派生
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public record RoleResponse(
        UUID id,
        String code,
        String name,
        String description,
        boolean builtIn,
        String scope,
        long permissionCount,
        long memberCount,
        String accent) {
}
