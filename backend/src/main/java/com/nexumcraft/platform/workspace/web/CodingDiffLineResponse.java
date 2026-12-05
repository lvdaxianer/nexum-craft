package com.nexumcraft.platform.workspace.web;

/** Coding 差异行；当前真实工作区尚未建立基线时返回空集合。 */
public record CodingDiffLineResponse(
        String type,
        Integer oldLine,
        Integer newLine,
        String content) {
}
