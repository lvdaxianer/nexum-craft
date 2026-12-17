package com.nexumcraft.platform.organization.web;

import java.util.UUID;

/**
 * 组织权限目录响应。
 *
 * @param id 权限主键
 * @param code 权限编码
 * @param name 权限名称
 * @param description 权限描述
 * @param type 权限类型
 * @param route 菜单路由，功能权限为空字符串
 * @param groupCode 父菜单分组编码，功能权限为空字符串
 * @param groupName 父菜单分组名称，功能权限为空字符串
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
public record PermissionResponse(
        UUID id,
        String code,
        String name,
        String description,
        PermissionType type,
        String route,
        String groupCode,
        String groupName) {
}
