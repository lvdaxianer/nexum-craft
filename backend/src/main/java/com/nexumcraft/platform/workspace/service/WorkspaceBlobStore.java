package com.nexumcraft.platform.workspace.service;

import java.io.InputStream;

/**
 * 工作区版本 blob 存储端口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public interface WorkspaceBlobStore {
    /**
     * 按内容 hash 幂等保存 blob。
     *
     * @param platformId 平台标识
     * @param hash 内容摘要
     * @param content 内容流
     * @param contentLength 内容长度
     * @param contentType 内容类型
     * @return 已保存 blob 元数据
     */
    StoredWorkspaceBlob store(String platformId, String hash, InputStream content,
            long contentLength, String contentType);

    /**
     * 打开指定 blob。
     *
     * @param platformId 平台标识
     * @param hash 内容摘要
     * @return 下载句柄
     */
    WorkspaceBlobDownload open(String platformId, String hash);

    /**
     * 检查指定 blob 是否存在。
     *
     * @param platformId 平台标识
     * @param hash 内容摘要
     * @return 是否存在
     */
    boolean exists(String platformId, String hash);

    /**
     * 删除指定 blob，重复删除视为成功。
     *
     * @param platformId 平台标识
     * @param hash 内容摘要
     */
    void delete(String platformId, String hash);
}
