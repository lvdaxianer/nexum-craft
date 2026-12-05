package com.nexumcraft.platform.workspace.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 克隆工作区请求。 */
public record WorkspaceCloneRequest(@NotBlank @Size(max = 128) String name) {
}
