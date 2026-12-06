package com.nexumcraft.platform.workspace.web;

/** 工作区终端上传结果，path 为虚拟路径。 */
public record TerminalUploadResponse(
        String path,
        long size) {
}
