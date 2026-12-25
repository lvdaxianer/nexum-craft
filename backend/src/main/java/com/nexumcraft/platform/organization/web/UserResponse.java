package com.nexumcraft.platform.organization.web;

import java.util.UUID;

import java.util.List;

/**
 * 组织用户目录响应。
 *
 * @param id 用户主键
 * @param name 展示名称
 * @param username 登录名
 * @param email 用户管理邮箱
 * @param departmentId 所属部门主键
 * @param departmentName 所属部门名称
 * @param roleName 首个角色名称
 * @param roleNames 角色名称列表
 * @param roleIds 角色主键列表
 * @param status 前端状态标识，取值为 active 或 disabled
 * @param lastActive 最后活跃展示值，当前阶段未计算时为空字符串
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public record UserResponse(
        UUID id,
        String name,
        String username,
        String email,
        UUID departmentId,
        String departmentName,
        String roleName,
        List<String> roleNames,
        List<UUID> roleIds,
        String status,
        String lastActive) {
    /**
     * 规范化角色集合。
     *
     * @param id 用户主键
     * @param name 展示名称
     * @param username 登录名
     * @param departmentId 所属部门主键
     * @param departmentName 所属部门名称
     * @param roleName 首个角色名称
     * @param roleNames 角色名称列表
     * @param roleIds 角色主键列表
     * @param status 用户状态
     * @param lastActive 最后活跃展示值
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public UserResponse {
        roleNames = roleNames == null ? List.of() : List.copyOf(roleNames);
        roleIds = roleIds == null ? List.of() : List.copyOf(roleIds);
    }
}
