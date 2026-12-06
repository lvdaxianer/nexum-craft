package com.nexumcraft.platform.organization.web;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 管理员创建平台用户请求。
 *
 * @param username 登录名
 * @param password 初始密码
 * @param displayName 展示名称
 * @param departmentId 所属部门主键
 * @param roleIds 初始角色主键
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public record CreateUserRequest(
        @NotBlank @Size(max = 128) String username,
        @NotBlank @Size(min = 12, max = 128) String password,
        @NotBlank @Size(max = 128) String displayName,
        UUID departmentId,
        @Size(max = 50) List<UUID> roleIds) {
}
