package com.nexumcraft.platform.workspace.web;

/** 工作区终端命令执行结果，output 为可直接渲染的 ANSI 文本。 */
public record TerminalExecResponse(
        String output,
        String cwd,
        int exitCode,
        boolean truncated) {
}
