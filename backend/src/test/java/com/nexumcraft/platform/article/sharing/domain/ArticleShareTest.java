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

    @Test
    void keepsFileRepresentationMetadataForPreviewAndDownload() {
        ArticleShare share = ArticleShare.create(ArticleShareDraft.builder()
                .platformId("article-share-test")
                .scopeType(ArticleShareScopeType.QUICK_SESSION)
                .scopeId(UUID.randomUUID())
                .workspaceId(UUID.randomUUID())
                .sourcePath("reports/budget.xlsx")
                .title("预算")
                .contentSnapshot("UEsDBA==")
                .contentHash("content-sha256")
                .fileName("budget.xlsx")
                .contentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                .previewKind("XLSX")
                .contentEncoding("BASE64")
                .fileSize(4)
                .tokenDigest("token-digest")
                .expiresAt(Instant.parse("2026-12-31T00:00:00Z"))
                .actorId(UUID.randomUUID())
                .idempotencyKey("request-1")
                .build());

        assertThat(share.getFileName()).isEqualTo("budget.xlsx");
        assertThat(share.getContentType()).isEqualTo("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        assertThat(share.getPreviewKind()).isEqualTo("XLSX");
        assertThat(share.getContentEncoding()).isEqualTo("BASE64");
        assertThat(share.getFileSize()).isEqualTo(4);
    }
}
