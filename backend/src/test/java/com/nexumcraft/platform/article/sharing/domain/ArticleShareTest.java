package com.nexumcraft.platform.article.sharing.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** 验证文章分享快照的核心安全不变量。 */
class ArticleShareTest {
    @Test
    void keepsOnlyTokenDigestAndAllowsRevokeAndExpiryChecks() {
        Instant expiresAt = Instant.parse("2026-12-31T00:00:00Z");
        ArticleShare share = ArticleShare.create(ArticleShareDraft.builder()
                .platformId("article-share-test")
                .scopeType(ArticleShareScopeType.QUICK_SESSION)
                .scopeId(UUID.randomUUID())
                .workspaceId(UUID.randomUUID())
                .sourcePath("references/design/article.md")
                .title("文章标题")
                .contentSnapshot("# 快照内容")
                .contentHash("content-sha256")
                .tokenDigest("token-digest")
                .expiresAt(expiresAt)
                .actorId(UUID.randomUUID())
                .idempotencyKey("request-1")
                .build());

        assertThat(share.getTokenDigest()).isEqualTo("token-digest");
        assertThat(share.getContentSnapshot()).isEqualTo("# 快照内容");
        assertThat(share.isAccessibleAt(Instant.parse("2026-12-30T00:00:00Z"))).isTrue();
        assertThat(share.isAccessibleAt(Instant.parse("2027-01-01T00:00:00Z"))).isFalse();

        share.revoke();

        assertThat(share.isRevoked()).isTrue();
        assertThat(share.isAccessibleAt(Instant.parse("2026-12-30T00:00:00Z"))).isFalse();
    }
}
