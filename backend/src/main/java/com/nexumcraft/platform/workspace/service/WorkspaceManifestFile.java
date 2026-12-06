package com.nexumcraft.platform.workspace.service;

/**
 * 当前受管目录中的 manifest 文件摘要。
 *
 * @param path 相对 scope 的虚拟路径
 * @param hash 内容摘要
 * @param sizeBytes 文件大小
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public record WorkspaceManifestFile(String path, String hash, long sizeBytes) {
}
