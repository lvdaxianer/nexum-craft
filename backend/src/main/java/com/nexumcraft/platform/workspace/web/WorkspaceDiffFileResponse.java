package com.nexumcraft.platform.workspace.web;

/** 文件级差异条目。 */
public record WorkspaceDiffFileResponse(
        String path,
        String changeType,
        int addLines,
        int delLines,
        long sizeFrom,
        long sizeTo,
        boolean binary,
        boolean truncated,
        boolean contentDeferred) {
}
