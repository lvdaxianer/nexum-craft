package com.nexumcraft.platform.auth.web;

import java.util.UUID;

import java.util.List;

/**
 * 对外返回的安全用户摘要，不包含密码或令牌摘要。
 *
 * @param id 用户主键
 * @param username 登录名
 * @param displayName 展示名称
 * @param email 用户管理邮箱
 * @param departmentName 部门名称
 * @param roleCodes 角色编码
 * @param roleNames 角色名称
 * @param permissionCodes 权限编码
 * @param personalSkillVersion 当前用户个人 Skill 集合版本
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
public record UserSummary(
        UUID id,
        String username,
        String displayName,
        String email,
        String departmentName,
        List<String> roleCodes,
        List<String> roleNames,
        List<String> permissionCodes,
        long personalSkillVersion) {
    public UserSummary(
            UUID id, String username, String displayName, String email, String departmentName,
            List<String> roleCodes, List<String> roleNames, List<String> permissionCodes) {
        this(id, username, displayName, email, departmentName, roleCodes, roleNames,
                permissionCodes, 1L);
    }

    /**
     * 规范化角色集合，避免响应暴露可变集合。
     *
     * @param id 用户主键
     * @param username 登录名
     * @param displayName 展示名称
     * @param departmentName 部门名称
     * @param roleCodes 角色编码
     * @param roleNames 角色名称
     * @param permissionCodes 权限编码
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    public UserSummary {
        roleCodes = roleCodes == null ? List.of() : List.copyOf(roleCodes);
        roleNames = roleNames == null ? List.of() : List.copyOf(roleNames);
        permissionCodes = permissionCodes == null ? List.of() : List.copyOf(permissionCodes);
    }
}
