package com.nexumcraft.platform.organization.security;

/**
 * 叶子菜单权限目录项。
 *
 * @param code 菜单权限编码
 * @param name 菜单名称
 * @param route 前端路由
 * @param groupCode 父菜单分组编码，不是授权编码
 * @param groupName 父菜单分组名称
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
public record MenuPermissionDefinition(
        String code,
        String name,
        String route,
        String groupCode,
        String groupName) {
}
