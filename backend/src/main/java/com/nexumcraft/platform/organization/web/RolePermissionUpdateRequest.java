package com.nexumcraft.platform.organization.web;

import java.util.UUID;

import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 管理员替换角色权限集合请求。
 *
 * @param permissionIds 当前角色应拥有的权限主键
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public record RolePermissionUpdateRequest(@Size(max = 100) List<UUID> permissionIds) {
}
