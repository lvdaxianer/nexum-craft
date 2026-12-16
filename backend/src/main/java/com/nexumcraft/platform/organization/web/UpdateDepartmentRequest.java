package com.nexumcraft.platform.organization.web;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 更新部门请求。
 *
 * @param parentId 父部门主键
 * @param name 部门名称
 * @param sortOrder 排序值
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
public record UpdateDepartmentRequest(
        UUID parentId,
        @NotBlank @Size(max = 128) String name,
        @NotNull Integer sortOrder) {
}
