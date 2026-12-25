package com.nexumcraft.platform.organization.web;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Email;
import com.nexumcraft.platform.auth.web.EncryptedPassword;
import java.util.List;

/**
 * 管理员创建平台用户请求。
 *
 * @param username 登录名
 * @param password 初始密码加密载荷
 * @param displayName 展示名称
 * @param email 用户管理邮箱
 * @param departmentId 所属部门主键
 * @param roleIds 初始角色主键
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public record CreateUserRequest(
        @NotBlank @Size(max = 128) String username,
        @NotNull @Valid EncryptedPassword password,
        @NotBlank @Size(max = 128) String displayName,
        @NotBlank @Email @Size(max = 320) String email,
        UUID departmentId,
        @Size(max = 50) List<UUID> roleIds) {
}
