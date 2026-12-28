package com.nexumcraft.platform.article.sharing.service;

/**
 * 从工作区文件读取出的文章快照，不包含任何物理路径信息。
 *
 * @param sourcePath 工作区相对路径
 * @param title 文章标题
 * @param content UTF-8 Markdown 正文
 * @param contentHash 正文 SHA-256 摘要
 * @param byteSize 正文原始字节数
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
public record WorkspaceArticleSnapshot(
        String sourcePath,
        String title,
        String content,
        String contentHash,
        long byteSize) {
}
