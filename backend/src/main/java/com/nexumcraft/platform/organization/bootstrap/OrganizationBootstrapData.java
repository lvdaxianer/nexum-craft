package com.nexumcraft.platform.organization.bootstrap;

import java.util.List;

/**
 * 可编辑的组织初始化数据模型。
 *
 * @param departments 部门定义
 * @param roles 角色定义
 * @param users 用户定义
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
public record OrganizationBootstrapData(
        List<DepartmentData> departments,
        List<RoleData> roles,
        List<UserData> users) {
    /**
     * 将可选数组统一为空列表，避免配置文件省略字段时出现空指针。
     */
    public OrganizationBootstrapData {
        departments = departments == null ? List.of() : List.copyOf(departments);
        roles = roles == null ? List.of() : List.copyOf(roles);
        users = users == null ? List.of() : List.copyOf(users);
    }

    /**
     * 部门初始化定义。
     *
     * @param key 部门引用键
     * @param name 部门名称
     * @param parentKey 父部门引用键
     * @param sortOrder 排序值
     */
    public record DepartmentData(String key, String name, String parentKey, Integer sortOrder) {
    }

    /**
     * 角色初始化定义。
     *
     * @param code 角色编码
     * @param name 角色名称
     * @param description 角色描述
     * @param builtIn 是否为内置角色
     * @param permissionCodes 权限编码，`*` 表示全部已注册菜单权限和用户管理权限
     */
    public record RoleData(
            String code,
            String name,
            String description,
            boolean builtIn,
            List<String> permissionCodes) {
        /** 将可选权限数组统一为空列表。 */
        public RoleData {
            permissionCodes = permissionCodes == null ? List.of() : List.copyOf(permissionCodes);
        }
    }

    /**
     * 用户初始化定义。
     *
     * @param credentialKey 认证配置键，目前支持 admin 和 developer
     * @param displayName JSON 中的展示名称回退值
     * @param departmentKey 部门引用键
     * @param roleCodes 角色编码
     */
    public record UserData(
            String credentialKey,
            String displayName,
            String departmentKey,
            List<String> roleCodes) {
        /** 将可选角色数组统一为空列表。 */
        public UserData {
            roleCodes = roleCodes == null ? List.of() : List.copyOf(roleCodes);
        }
    }
}
