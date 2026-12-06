package com.nexumcraft.platform.workspace.service;

import java.io.IOException;
import java.io.InputStream;

/**
 * 工作区 blob 下载句柄，负责释放 Dinghai 下载资源。
 *
 * @param content 内容流
 * @param contentLength 内容长度
 * @param contentType 内容类型
 * @param delegateClose 底层下载句柄关闭动作
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public record WorkspaceBlobDownload(
        InputStream content,
        long contentLength,
        String contentType,
        Runnable delegateClose) implements AutoCloseable {
    /**
     * 关闭内容流和底层下载句柄。
     *
     * @throws IOException 关闭失败
     */
    @Override
    public void close() throws IOException {
        try {
            content.close();
            delegateClose.run();
        } catch (RuntimeException exception) {
            throw new IOException("workspace blob download close failed", exception);
        }
    }
}
