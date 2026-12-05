package com.nexumcraft.platform.skill.service;

import java.io.IOException;
import java.io.InputStream;

/**
 * Skill 文件下载流，负责释放底层 Dinghai 下载句柄。
 *
 * @param content 文件内容
 * @param contentLength 文件长度
 * @param contentType 文件媒体类型
 * @param delegateClose 底层关闭动作
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public record SkillFileDownload(
        InputStream content,
        long contentLength,
        String contentType,
        Runnable delegateClose) implements AutoCloseable {
    /**
     * 关闭底层下载句柄。
     *
     * @throws IOException 底层关闭失败
     */
    @Override
    public void close() throws IOException {
        try {
            content.close();
            delegateClose.run();
        } catch (RuntimeException exception) {
            throw new IOException("skill download close failed", exception);
        }
    }
}
