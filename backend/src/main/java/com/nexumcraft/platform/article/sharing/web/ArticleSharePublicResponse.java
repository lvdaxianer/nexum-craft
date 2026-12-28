package com.nexumcraft.platform.article.sharing.web;

import java.time.Instant;

/** 匿名公开文件快照响应，不包含源路径和内部标识。 */
public record ArticleSharePublicResponse(
        String title,
        String content,
        Instant expiresAt,
        String fileName,
        String contentType,
        String previewKind,
        long fileSize,
        String downloadUrl) {
    /** 保持旧 Markdown 公开响应构造兼容。 */
    public ArticleSharePublicResponse(String title, String content, Instant expiresAt) {
        this(title, content, expiresAt, "article.md", "text/markdown", "MARKDOWN",
                content == null ? 0 : content.getBytes(java.nio.charset.StandardCharsets.UTF_8).length, null);
    }
}
