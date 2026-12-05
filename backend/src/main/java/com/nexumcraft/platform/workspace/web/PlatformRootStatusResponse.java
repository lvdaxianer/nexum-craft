package com.nexumcraft.platform.workspace.web;

/** 平台根目录可用性响应。 */
public record PlatformRootStatusResponse(
        boolean configured,
        boolean usable,
        String status,
        String message) {
}
