package com.nexumcraft.platform.organization.web;

import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Email;
import jakarta.validation.Valid;
import com.nexumcraft.platform.auth.web.EncryptedPassword;

/**
 * 管理员更新平台用户资料请求。
 *
 * @param displayName 展示名称
 * @param departmentId 所属部门主键
 * @param email 用户管理邮箱
 * @param roleIds 角色主键列表
 * @param password 可选的新密码加密载荷
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
public record UpdateUserRequest(
        @NotBlank @Size(max = 128) String displayName,
        @NotBlank @Email @Size(max = 320) String email,
        UUID departmentId,
        @Size(max = 50) List<UUID> roleIds,
        @Valid EncryptedPassword password) {
}
