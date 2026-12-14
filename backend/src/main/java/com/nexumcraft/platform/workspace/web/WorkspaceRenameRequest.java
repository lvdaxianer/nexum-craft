package com.nexumcraft.platform.workspace.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 修改工作区名称请求。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-14
 */
public record WorkspaceRenameRequest(
        @NotBlank @Size(max = 128) String name) {
}
