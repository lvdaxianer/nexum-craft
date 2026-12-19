package com.nexumcraft.platform.workspace.web;

/** Coding 文件树节点及文件内容。 */
public record CodingFileResponse(
        String id,
        String name,
        String path,
        String kind,
        String language,
        String content,
        String saveStatus,
        boolean binary) {
}
