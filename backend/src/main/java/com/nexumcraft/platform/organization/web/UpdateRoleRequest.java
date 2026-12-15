package com.nexumcraft.platform.organization.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 更新角色请求。
 *
 * @param code 角色编码
 * @param name 角色名称
 * @param description 角色描述
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
public record UpdateRoleRequest(
        @NotBlank @Size(max = 128) String code,
        @NotBlank @Size(max = 128) String name,
        @Size(max = 500) String description) {
}
