package com.nexumcraft.platform.article.sharing.web;

import java.util.List;

/** 文章共享管理分页响应。 */
public record ArticleSharePageResponse(
        List<ArticleShareResponse> items,
        int page,
        int pageSize,
        long total,
        int totalPages,
        boolean hasNext) {
}
