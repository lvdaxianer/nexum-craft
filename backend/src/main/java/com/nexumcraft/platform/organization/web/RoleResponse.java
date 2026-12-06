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
 * @param scope 角色作用域，当前阶段为空字符串
 * @param permissionCount 权限数量，当前阶段暂返回 0
 * @param memberCount 用户数量，当前阶段暂返回 0
 * @param accent 前端展示色，当前阶段为空字符串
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
