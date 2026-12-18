package com.nexumcraft.platform.project.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 项目创建或初始化时提交的一个 Git 仓库配置。 */
public record ProjectRepositoryRequest(
        @NotBlank @Size(max = 512) String source,
        @Size(max = 128) String purpose,
        @Size(max = 128) String branch) {
    public ProjectRepositoryRequest {
        source = source == null ? "" : source.trim();
        purpose = purpose == null || purpose.isBlank() ? null : purpose.trim();
        branch = branch == null || branch.isBlank() ? "main" : branch.trim();
    }
}
