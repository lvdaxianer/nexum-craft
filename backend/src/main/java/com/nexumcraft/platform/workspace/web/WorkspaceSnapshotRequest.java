package com.nexumcraft.platform.workspace.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 创建工作区快照请求。 */
public record WorkspaceSnapshotRequest(@NotBlank @Size(max = 128) String name) {
}
