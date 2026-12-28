package com.nexumcraft.platform.article.sharing.service;

/**
 * 从工作区文件读取出的不可变快照，不包含任何物理路径信息。
 *
 * @param sourcePath 工作区相对路径
 * @param title 文章标题
 * @param content UTF-8 正文或 Base64 编码的原始文件内容
 * @param contentHash 正文 SHA-256 摘要
 * @param byteSize 文件原始字节数
 * @param fileName 文件名
 * @param contentType 文件媒体类型
 * @param previewKind 公开页预览模式
 * @param contentEncoding 快照内容编码
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
public record WorkspaceArticleSnapshot(
        String sourcePath,
        String title,
        String content,
        String contentHash,
        long byteSize,
        String fileName,
        String contentType,
        String previewKind,
        String contentEncoding) {
    /** 保持旧调用方的 Markdown 快照构造兼容。 */
    public WorkspaceArticleSnapshot(
            String sourcePath, String title, String content, String contentHash, long byteSize) {
        this(sourcePath, title, content, contentHash, byteSize,
                fileNameOf(sourcePath), "text/markdown", "MARKDOWN", "UTF8");
    }

    private static String fileNameOf(String sourcePath) {
        int separator = sourcePath == null ? -1 : sourcePath.lastIndexOf('/');
        return sourcePath == null ? "file" : sourcePath.substring(separator + 1);
    }
}
