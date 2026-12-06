package com.nexumcraft.platform.organization.web;

import java.util.UUID;

import java.util.List;

/**
 * 部门树节点响应。
 *
 * @param id 部门主键
 * @param name 部门名称
 * @param parentId 父部门主键
 * @param sortOrder 排序值
 * @param leadName 负责人名称，当前数据模型未设置时为空字符串
 * @param memberCount 直接成员数量
 * @param children 子部门主键列表
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public record DepartmentResponse(
        UUID id,
        String name,
        UUID parentId,
        Integer sortOrder,
        String leadName,
        long memberCount,
        List<UUID> children) {
    /**
     * 规范化子部门集合。
     *
     * @param id 部门主键
     * @param name 部门名称
     * @param parentId 父部门主键
     * @param sortOrder 排序值
     * @param leadName 负责人名称
     * @param memberCount 直接成员数量
     * @param children 子部门主键列表
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public DepartmentResponse {
        children = children == null ? List.of() : List.copyOf(children);
    }
}
