package com.nexumcraft.platform.article.sharing.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.nexumcraft.platform.article.sharing.domain.ArticleShare;
import com.nexumcraft.platform.article.sharing.domain.ArticleShareDraft;
import com.nexumcraft.platform.article.sharing.domain.ArticleShareScopeType;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

/** 验证文章分享快照、范围查询和幂等键落库行为。 */
@DataJpaTest
@ActiveProfiles("test")
class ArticleSharePersistenceTest {
    @Autowired
    private ArticleShareRepository repository;

    @Test
    void persistsSnapshotAndFindsItByScopeAndDigest() {
        UUID scopeId = UUID.randomUUID();
        UUID workspaceId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        ArticleShare share = ArticleShare.create(ArticleShareDraft.builder()
                .platformId("article-share-persistence-test")
                .scopeType(ArticleShareScopeType.WORKSPACE_SESSION)
                .scopeId(scopeId)
                .workspaceId(workspaceId)
                .sourcePath("references/design/article.md")
                .title("文章标题")
                .contentSnapshot("# 快照")
                .contentHash("hash-1")
                .tokenDigest("digest-1")
                .expiresAt(Instant.parse("2026-12-31T00:00:00Z"))
                .actorId(actorId)
                .idempotencyKey("request-1")
                .build());

        repository.saveAndFlush(share);
        repository.flush();

        assertThat(repository.findByPlatformIdAndTokenDigest(
                "article-share-persistence-test", "digest-1"))
                .get()
                .extracting(ArticleShare::getContentSnapshot, ArticleShare::getSourcePath)
                .containsExactly("# 快照", "references/design/article.md");
        assertThat(repository.findByPlatformIdAndScopeTypeAndScopeIdOrderByCreatedAtDesc(
                "article-share-persistence-test", ArticleShareScopeType.WORKSPACE_SESSION, scopeId,
                PageRequest.of(0, 20)).getContent())
                .extracting(ArticleShare::getId)
                .containsExactly(share.getId());
        assertThat(repository.findByPlatformIdAndScopeTypeAndScopeIdAndSourcePathAndContentHashAndIdempotencyKey(
                "article-share-persistence-test", ArticleShareScopeType.WORKSPACE_SESSION, scopeId,
                "references/design/article.md", "hash-1", "request-1"))
                .contains(share);
    }
}
