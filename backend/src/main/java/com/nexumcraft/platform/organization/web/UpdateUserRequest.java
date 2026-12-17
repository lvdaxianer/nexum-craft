package com.nexumcraft.platform.organization.web;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 管理员更新平台用户资料请求。
 *
 * @param displayName 展示名称
 * @param departmentId 所属部门主键
 * @param roleIds 角色主键列表
 * @param password 可选的新密码
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
public record UpdateUserRequest(
        @NotBlank @Size(max = 128) String displayName,
        UUID departmentId,
        @Size(max = 50) List<UUID> roleIds,
        @Size(max = 128) String password) {
}
