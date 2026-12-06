package com.nexumcraft.platform.workspace.service;

/**
 * 已保存工作区 blob 的存储元数据。
 *
 * @param objectKey Dinghai 对象 Key
 * @param contentLength 内容长度
 * @param contentType 内容类型
 * @param hash 内容摘要
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public record StoredWorkspaceBlob(
        String objectKey,
        long contentLength,
        String contentType,
        String hash) {
}
