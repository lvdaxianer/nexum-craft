package com.nexumcraft.platform.workspace.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 工作区终端命令执行请求。 */
public record TerminalExecRequest(
        @NotBlank @Size(max = 512) String command,
        @Size(max = 512) String cwd) {
}
