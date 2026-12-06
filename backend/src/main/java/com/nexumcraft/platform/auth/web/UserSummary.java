package com.nexumcraft.platform.auth.web;

import java.util.UUID;

import java.util.List;

/**
 * 对外返回的安全用户摘要，不包含密码或令牌摘要。
 *
 * @param id 用户主键
 * @param username 登录名
 * @param displayName 展示名称
 * @param departmentName 部门名称
 * @param roleNames 角色名称
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public record UserSummary(
        UUID id,
        String username,
        String displayName,
        String departmentName,
        List<String> roleNames) {
    /**
     * 规范化角色集合，避免响应暴露可变集合。
     *
     * @param id 用户主键
     * @param username 登录名
     * @param displayName 展示名称
     * @param departmentName 部门名称
     * @param roleNames 角色名称
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public UserSummary {
        roleNames = roleNames == null ? List.of() : List.copyOf(roleNames);
    }
}
