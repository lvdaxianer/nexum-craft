package com.nexumcraft.platform.organization.web;

import java.util.UUID;

import java.util.List;

/**
 * 角色权限集合响应。
 *
 * @param roleId 角色主键
 * @param permissionIds 当前权限主键
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public record RolePermissionResponse(UUID roleId, List<UUID> permissionIds) {
}
