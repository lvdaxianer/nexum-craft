package com.nexumcraft.platform.workspace.web;

import jakarta.validation.constraints.NotBlank;

/** 工作区永久删除的显式确认请求。 */
public record WorkspaceDeleteRequest(@NotBlank String confirmation) {
    public WorkspaceDeleteRequest {
        confirmation = confirmation == null ? "" : confirmation.trim();
    }
}
