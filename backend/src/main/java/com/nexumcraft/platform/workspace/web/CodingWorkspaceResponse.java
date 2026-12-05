package com.nexumcraft.platform.workspace.web;

import java.util.List;

/** Coding 工作台真实文件和输出响应。 */
public record CodingWorkspaceResponse(
        List<CodingFileResponse> files,
        List<CodingTerminalLineResponse> terminalLines,
        List<CodingDiffLineResponse> diffLines) {
}
