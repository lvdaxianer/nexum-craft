package com.nexumcraft.platform.workspace.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Fork 工作区请求。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-13
 */
public record WorkspaceCloneRequest(
        @NotBlank @Size(max = 128) String name,
        @Size(max = 128) String branch) {
    public WorkspaceCloneRequest {
        branch = branch == null ? "" : branch;
    }
}
