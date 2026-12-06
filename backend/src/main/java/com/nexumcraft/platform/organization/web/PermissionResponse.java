package com.nexumcraft.platform.organization.web;

import java.util.UUID;

/**
 * 组织权限目录响应。
 *
 * @param id 权限主键
 * @param code 权限编码
 * @param name 权限名称
 * @param description 权限描述
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public record PermissionResponse(UUID id, String code, String name, String description) {
}
