package com.nexumcraft.platform.article.sharing.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** 验证文章共享令牌的随机性、摘要和密文往返。 */
class ArticleShareTokenCipherTest {
    @Test
    void issuesOpaqueTokenAndRoundTripsEncryptedValue() {
        ArticleShareTokenCipher cipher = new ArticleShareTokenCipher("test-share-secret");

        String first = cipher.issue();
        String second = cipher.issue();

        assertThat(first).isNotEqualTo(second);
        assertThat(cipher.digest(first)).hasSize(64);
        assertThat(cipher.decrypt(cipher.encrypt(first))).isEqualTo(first);
    }
}
