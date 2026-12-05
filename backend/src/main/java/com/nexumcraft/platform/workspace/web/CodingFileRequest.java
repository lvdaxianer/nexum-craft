package com.nexumcraft.platform.workspace.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Coding 文件保存请求。 */
public record CodingFileRequest(
        @NotBlank String path,
        @NotNull String content) {
}
