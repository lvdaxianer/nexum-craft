package com.nexumcraft.platform.article.sharing.web;

import java.time.Instant;

/** 匿名公开文章快照响应，不包含源路径和内部标识。 */
public record ArticleSharePublicResponse(String title, String content, Instant expiresAt) {
}
