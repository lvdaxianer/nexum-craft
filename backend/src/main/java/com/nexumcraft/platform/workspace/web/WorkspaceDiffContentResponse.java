package com.nexumcraft.platform.workspace.web;

/** 单文件内容差异响应；二进制或超大文件不返回内容。 */
public record WorkspaceDiffContentResponse(
        String path,
        String fromContent,
        String toContent,
        boolean truncated,
        boolean binary,
        long sizeFrom,
        long sizeTo,
        int addLines,
        int delLines) {
}
