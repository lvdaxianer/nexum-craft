package com.nexumcraft.platform.common.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** 防止文章分享接口错误码在客户端契约中发生漂移。 */
class ArticleShareErrorCodeTest {
    @Test
    void exposesStableArticleShareErrorCodes() {
        assertThat(ApiErrorCode.ARTICLE_SHARE_NOT_FOUND.code()).isEqualTo("ARTICLE_SHARE_NOT_FOUND");
        assertThat(ApiErrorCode.ARTICLE_SHARE_INVALID_STATE.code())
                .isEqualTo("ARTICLE_SHARE_INVALID_STATE");
        assertThat(ApiErrorCode.ARTICLE_SHARE_PATH_INVALID.code())
                .isEqualTo("ARTICLE_SHARE_PATH_INVALID");
        assertThat(ApiErrorCode.ARTICLE_SHARE_WORKSPACE_UNAVAILABLE.code())
                .isEqualTo("ARTICLE_SHARE_WORKSPACE_UNAVAILABLE");
        assertThat(ApiErrorCode.ARTICLE_SHARE_CONTENT_INVALID.code())
                .isEqualTo("ARTICLE_SHARE_CONTENT_INVALID");
        assertThat(ApiErrorCode.ARTICLE_SHARE_TOKEN_INVALID.code())
                .isEqualTo("ARTICLE_SHARE_TOKEN_INVALID");
        assertThat(ApiErrorCode.ARTICLE_SHARE_IDEMPOTENCY_CONFLICT.code())
                .isEqualTo("ARTICLE_SHARE_IDEMPOTENCY_CONFLICT");
    }
}
