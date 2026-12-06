package com.nexumcraft.platform.workspace.web;

import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

/** 创建工作区请求。 */
public record WorkspaceRequest(
        @NotNull UUID projectId,
        @NotBlank @Size(max = 128) String name,
        @Size(max = 128) String branch,
        @Size(max = 32) List<@Valid @NotBlank @Size(max = 64) String> tags) {
    public WorkspaceRequest {
        branch = branch == null ? "" : branch;
        tags = tags == null ? List.of() : List.copyOf(tags);
    }
}
