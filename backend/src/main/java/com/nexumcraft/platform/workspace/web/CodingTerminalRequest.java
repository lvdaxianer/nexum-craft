package com.nexumcraft.platform.workspace.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Coding 受控终端请求。 */
public record CodingTerminalRequest(
        @NotBlank @Size(max = 256) String command) {
}
