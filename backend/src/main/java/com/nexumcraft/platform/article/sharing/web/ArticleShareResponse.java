package com.nexumcraft.platform.article.sharing.web;

import com.nexumcraft.platform.article.sharing.domain.ArticleShareStatus;
import java.time.Instant;
import java.util.UUID;

/** 受保护共享管理响应，不暴露物理路径或令牌摘要。 */
public record ArticleShareResponse(
        UUID id,
        String title,
        String sourcePath,
        String publicUrl,
        Instant expiresAt,
        ArticleShareStatus status,
        Instant createdAt,
        Instant revokedAt) {
}
