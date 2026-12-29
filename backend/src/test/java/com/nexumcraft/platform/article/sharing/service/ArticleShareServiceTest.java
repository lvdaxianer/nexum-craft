package com.nexumcraft.platform.article.sharing.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.article.sharing.domain.ArticleShare;
import com.nexumcraft.platform.article.sharing.domain.ArticleShareDraft;
import com.nexumcraft.platform.article.sharing.domain.ArticleShareScopeType;
import com.nexumcraft.platform.article.sharing.repository.ArticleShareRepository;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.article.sharing.web.ArticleShareCreateRequest;
import com.nexumcraft.platform.article.sharing.web.ArticleSharePublicResponse;
import com.nexumcraft.platform.article.sharing.web.ArticleShareResponse;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.session.domain.ConversationSession;
import com.nexumcraft.platform.session.domain.ConversationSessionWorkspace;
import com.nexumcraft.platform.session.repository.ConversationSessionRepository;
import com.nexumcraft.platform.session.repository.ConversationSessionWorkspaceRepository;
import com.nexumcraft.platform.workspace.service.WorkspaceAccessPolicy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 验证受保护分享服务创建地址时复用当前快速会话工作区边界。 */
class ArticleShareServiceTest {
    @TempDir
    Path temp;

    /** 验证相同正文的重试只复用同一份文章快照。 */
    @Test
    void reusesOnlyTheSameSnapshotForAnIdempotentRetry() {
        AuthenticatedUser actor = new AuthenticatedUser(
                TestIds.id(7L), "platform-1", "operator", Set.of(), Set.of());
        UUID sessionId = UUID.randomUUID();
        UUID workspaceId = UUID.randomUUID();
        ConversationSession session = mock(ConversationSession.class);
        ConversationSessionWorkspace workspace = mock(ConversationSessionWorkspace.class);
        when(session.getWorkspaceId()).thenReturn(workspaceId);
        when(session.getStatus()).thenReturn(com.nexumcraft.platform.session.domain.ConversationSessionStatus.ACTIVE);
        when(workspace.getPath()).thenReturn("/safe/workspace");
        ConversationSessionRepository sessions = mock(ConversationSessionRepository.class);
        ConversationSessionWorkspaceRepository workspaces = mock(ConversationSessionWorkspaceRepository.class);
        when(sessions.findByPlatformIdAndOwnerIdAndId("platform-1", actor.id(), sessionId))
                .thenReturn(Optional.of(session));
        when(workspaces.findByPlatformIdAndOwnerIdAndId("platform-1", actor.id(), workspaceId))
                .thenReturn(Optional.of(workspace));
        WorkspaceArticleSnapshot snapshot = new WorkspaceArticleSnapshot(
                "article.md", "文章", "# 新正文", "hash-new", 7);
        WorkspaceMarkdownSnapshotService snapshotService = mock(WorkspaceMarkdownSnapshotService.class);
        when(snapshotService.snapshot(Path.of("/safe/workspace"), "article.md", ""))
                .thenReturn(snapshot);
        ArticleShareTokenCipher tokenCipher = mock(ArticleShareTokenCipher.class);
        when(tokenCipher.issue()).thenReturn("new-token");
        when(tokenCipher.digest("new-token")).thenReturn("new-digest");
        when(tokenCipher.encrypt("new-token")).thenReturn("new-cipher");
        when(tokenCipher.decrypt("new-cipher")).thenReturn("new-token");
        when(tokenCipher.decrypt("cipher")).thenReturn("raw-token");
        ArticleShareRepository repository = mock(ArticleShareRepository.class);
        ArticleShare existing = share(Instant.now().plusSeconds(60));
        when(repository.findByPlatformIdAndScopeTypeAndScopeIdAndSourcePathAndContentHashAndIdempotencyKey(
                "platform-1", ArticleShareScopeType.QUICK_SESSION, sessionId,
                "article.md", "hash-new", "request-1")).thenReturn(Optional.of(existing));
        when(repository.saveAndFlush(any(ArticleShare.class))).thenAnswer(invocation -> invocation.getArgument(0));
        ArticleShareService service = new ArticleShareService(
                repository, sessions, workspaces, mock(WorkspaceAccessPolicy.class),
                snapshotService, tokenCipher, properties("https://cloud.example.com"));

        ArticleShareResponse response = service.create(
                actor, ArticleShareScopeType.QUICK_SESSION, sessionId,
                new ArticleShareCreateRequest("article.md", ""), "request-1");

        assertThat(response.publicUrl()).isEqualTo("https://cloud.example.com/share/articles/raw-token");
        verify(repository).findByPlatformIdAndScopeTypeAndScopeIdAndSourcePathAndContentHashAndIdempotencyKey(
                "platform-1", ArticleShareScopeType.QUICK_SESSION, sessionId,
                "article.md", "hash-new", "request-1");
    }

    @Test
    void createsSnapshotAndReturnsCopyablePublicUrl() {
        AuthenticatedUser actor = new AuthenticatedUser(
                TestIds.id(7L), "platform-1", "operator", Set.of(), Set.of());
        UUID sessionId = UUID.randomUUID();
        UUID workspaceId = UUID.randomUUID();
        ConversationSession session = mock(ConversationSession.class);
        ConversationSessionWorkspace workspace = mock(ConversationSessionWorkspace.class);
        when(session.getWorkspaceId()).thenReturn(workspaceId);
        when(session.getStatus()).thenReturn(com.nexumcraft.platform.session.domain.ConversationSessionStatus.ACTIVE);
        when(workspace.getPath()).thenReturn("/safe/workspace");

        ConversationSessionRepository sessions = mock(ConversationSessionRepository.class);
        ConversationSessionWorkspaceRepository workspaces = mock(ConversationSessionWorkspaceRepository.class);
        when(sessions.findByPlatformIdAndOwnerIdAndId("platform-1", actor.id(), sessionId))
                .thenReturn(Optional.of(session));
        when(workspaces.findByPlatformIdAndOwnerIdAndId("platform-1", actor.id(), workspaceId))
                .thenReturn(Optional.of(workspace));

        WorkspaceArticleSnapshot snapshot = new WorkspaceArticleSnapshot(
                "references/design/article.md", "文章", "# 正文", "hash-1", 7);
        WorkspaceMarkdownSnapshotService snapshotService = mock(WorkspaceMarkdownSnapshotService.class);
        when(snapshotService.snapshot(Path.of("/safe/workspace"), "references/design/article.md", ""))
                .thenReturn(snapshot);
        ArticleShareTokenCipher tokenCipher = mock(ArticleShareTokenCipher.class);
        when(tokenCipher.issue()).thenReturn("raw-token");
        when(tokenCipher.digest("raw-token")).thenReturn("digest");
        when(tokenCipher.encrypt("raw-token")).thenReturn("ciphertext");
        when(tokenCipher.decrypt("ciphertext")).thenReturn("raw-token");
        ArticleShareRepository repository = mock(ArticleShareRepository.class);
        when(repository.findByPlatformIdAndScopeTypeAndScopeIdAndSourcePathAndContentHashAndIdempotencyKey(
                any(), any(), any(), any(), any(), any())).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any(ArticleShare.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PlatformProperties properties = new PlatformProperties();
        properties.setPublicBaseUrl("https://cloud.example.com");
        ArticleShareService service = new ArticleShareService(
                repository, sessions, workspaces, mock(WorkspaceAccessPolicy.class),
                snapshotService, tokenCipher, properties);

        ArticleShareResponse response = service.create(
                actor, ArticleShareScopeType.QUICK_SESSION, sessionId,
                new ArticleShareCreateRequest("references/design/article.md", ""), "request-1");

        assertThat(response.publicUrl()).isEqualTo("https://cloud.example.com/share/articles/raw-token");
        assertThat(response.title()).isEqualTo("文章");
        assertThat(response.sourcePath()).isEqualTo("references/design/article.md");
    }

    @Test
    void resolvesLegacyPendingQuickWorkspaceToItsManagedDirectory() throws Exception {
        AuthenticatedUser actor = new AuthenticatedUser(
                TestIds.id(7L), "platform-1", "operator", Set.of(), Set.of());
        UUID sessionId = UUID.randomUUID();
        UUID workspaceId = UUID.randomUUID();
        ConversationSession session = mock(ConversationSession.class);
        ConversationSessionWorkspace workspace = mock(ConversationSessionWorkspace.class);
        when(session.getWorkspaceId()).thenReturn(workspaceId);
        when(session.getStatus()).thenReturn(com.nexumcraft.platform.session.domain.ConversationSessionStatus.ACTIVE);
        when(workspace.getId()).thenReturn(workspaceId);
        when(workspace.getPath()).thenReturn("_pending/legacy-workspace");
        Path managedRoot = temp.resolve("_sessions").resolve(workspaceId.toString());
        Files.createDirectories(managedRoot.resolve("artifacts"));

        ConversationSessionRepository sessions = mock(ConversationSessionRepository.class);
        ConversationSessionWorkspaceRepository workspaces = mock(ConversationSessionWorkspaceRepository.class);
        when(sessions.findByPlatformIdAndOwnerIdAndId("platform-1", actor.id(), sessionId))
                .thenReturn(Optional.of(session));
        when(workspaces.findByPlatformIdAndOwnerIdAndId("platform-1", actor.id(), workspaceId))
                .thenReturn(Optional.of(workspace));
        WorkspaceArticleSnapshot snapshot = new WorkspaceArticleSnapshot(
                "artifacts/a.md", "a", "# 内容", "hash-1", 5);
        WorkspaceMarkdownSnapshotService snapshotService = mock(WorkspaceMarkdownSnapshotService.class);
        when(snapshotService.snapshot(managedRoot, "artifacts/a.md", ""))
                .thenReturn(snapshot);
        ArticleShareTokenCipher tokenCipher = mock(ArticleShareTokenCipher.class);
        when(tokenCipher.issue()).thenReturn("raw-token");
        when(tokenCipher.digest("raw-token")).thenReturn("digest");
        when(tokenCipher.encrypt("raw-token")).thenReturn("ciphertext");
        when(tokenCipher.decrypt("ciphertext")).thenReturn("raw-token");
        ArticleShareRepository repository = mock(ArticleShareRepository.class);
        when(repository.findByPlatformIdAndScopeTypeAndScopeIdAndSourcePathAndContentHashAndIdempotencyKey(
                any(), any(), any(), any(), any(), any())).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any(ArticleShare.class))).thenAnswer(invocation -> invocation.getArgument(0));
        PlatformProperties properties = properties("https://cloud.example.com");
        properties.setPlatformId("platform-1");
        properties.setRootDirectory(temp.toString());
        ArticleShareService service = new ArticleShareService(
                repository, sessions, workspaces, mock(WorkspaceAccessPolicy.class),
                snapshotService, tokenCipher, properties);

        service.create(actor, ArticleShareScopeType.QUICK_SESSION, sessionId,
                new ArticleShareCreateRequest("artifacts/a.md", ""), "request-1");

        verify(snapshotService).snapshot(managedRoot, "artifacts/a.md", "");
    }

    @Test
    void readsOnlyActiveUnexpiredSnapshotThroughAnonymousToken() {
        ArticleShareRepository repository = mock(ArticleShareRepository.class);
        ArticleShareTokenCipher tokenCipher = mock(ArticleShareTokenCipher.class);
        PlatformProperties properties = new PlatformProperties();
        properties.setPlatformId("platform-1");
        properties.setPublicBaseUrl("https://cloud.example.com");
        ArticleShare share = share(Instant.now().plusSeconds(60));
        when(tokenCipher.digest("raw-token")).thenReturn("digest");
        when(repository.findByPlatformIdAndTokenDigest("platform-1", "digest"))
                .thenReturn(Optional.of(share));

        ArticleSharePublicResponse response = service(repository, tokenCipher, properties).publicRead("raw-token");

        assertThat(response.title()).isEqualTo("文章");
        assertThat(response.content()).isEqualTo("# 正文");
    }

    @Test
    void returnsBinaryMetadataWithoutEmbeddingBytesAndProvidesDownloadBytes() {
        ArticleShareRepository repository = mock(ArticleShareRepository.class);
        ArticleShareTokenCipher tokenCipher = mock(ArticleShareTokenCipher.class);
        PlatformProperties properties = new PlatformProperties();
        properties.setPlatformId("platform-1");
        properties.setPublicBaseUrl("https://cloud.example.com");
        ArticleShare share = ArticleShare.create(ArticleShareDraft.builder()
                .platformId("platform-1").scopeType(ArticleShareScopeType.WORKSPACE_SESSION)
                .scopeId(UUID.randomUUID()).workspaceId(UUID.randomUUID())
                .sourcePath("reports/budget.xlsx").title("预算")
                .contentSnapshot("AQID").contentHash("hash")
                .fileName("budget.xlsx")
                .contentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
                .previewKind("XLSX").contentEncoding("BASE64").fileSize(3)
                .tokenDigest("digest").tokenCiphertext("cipher")
                .expiresAt(Instant.now().plusSeconds(60)).actorId(TestIds.id(7L))
                .idempotencyKey("request-1").build());
        when(tokenCipher.digest("raw-token")).thenReturn("digest");
        when(repository.findByPlatformIdAndTokenDigest("platform-1", "digest"))
                .thenReturn(Optional.of(share));

        ArticleShareService service = service(repository, tokenCipher, properties);

        ArticleSharePublicResponse response = service.publicRead("raw-token");
        ArticleShareDownload download = service.download("raw-token");

        assertThat(response.content()).isNull();
        assertThat(response.previewKind()).isEqualTo("XLSX");
        assertThat(response.downloadUrl()).isEqualTo(
                "https://cloud.example.com/api/v1/public/article-shares/raw-token/download");
        assertThat(download.fileName()).isEqualTo("budget.xlsx");
        assertThat(download.bytes()).containsExactly(1, 2, 3);
    }

    @Test
    void rejectsRevokedOrExpiredSnapshotWithStableTokenError() {
        ArticleShareRepository repository = mock(ArticleShareRepository.class);
        ArticleShareTokenCipher tokenCipher = mock(ArticleShareTokenCipher.class);
        PlatformProperties properties = new PlatformProperties();
        properties.setPlatformId("platform-1");
        when(tokenCipher.digest("raw-token")).thenReturn("digest");
        when(repository.findByPlatformIdAndTokenDigest(eq("platform-1"), eq("digest")))
                .thenReturn(Optional.of(share(Instant.now().minusSeconds(1))))
                .thenReturn(Optional.of(revokedShare()));
        ArticleShareService service = service(repository, tokenCipher, properties);

        assertThatThrownBy(() -> service.publicRead("raw-token"))
                .isInstanceOf(ArticleShareException.class)
                .extracting("errorCode").isEqualTo(ApiErrorCode.ARTICLE_SHARE_TOKEN_INVALID);
        assertThatThrownBy(() -> service.publicRead("raw-token"))
                .isInstanceOf(ArticleShareException.class)
                .extracting("errorCode").isEqualTo(ApiErrorCode.ARTICLE_SHARE_TOKEN_INVALID);
    }

    @Test
    void rejectsQuickSessionThatDoesNotBelongToActor() {
        AuthenticatedUser actor = new AuthenticatedUser(
                TestIds.id(7L), "platform-1", "operator", Set.of(), Set.of());
        UUID sessionId = UUID.randomUUID();
        ConversationSessionRepository sessions = mock(ConversationSessionRepository.class);
        when(sessions.findByPlatformIdAndOwnerIdAndId("platform-1", actor.id(), sessionId))
                .thenReturn(Optional.empty());
        ArticleShareService service = new ArticleShareService(
                mock(ArticleShareRepository.class), sessions,
                mock(ConversationSessionWorkspaceRepository.class), mock(WorkspaceAccessPolicy.class),
                mock(WorkspaceMarkdownSnapshotService.class), mock(ArticleShareTokenCipher.class),
                new PlatformProperties());

        assertThatThrownBy(() -> service.create(
                actor, ArticleShareScopeType.QUICK_SESSION, sessionId,
                new ArticleShareCreateRequest("article.md", ""), "request-1"))
                .isInstanceOf(ArticleShareException.class)
                .extracting("errorCode").isEqualTo(ApiErrorCode.ARTICLE_SHARE_NOT_FOUND);
    }

    private ArticleShareService service(
            ArticleShareRepository repository, ArticleShareTokenCipher tokenCipher,
            PlatformProperties properties) {
        return new ArticleShareService(repository, null, null, null, null, tokenCipher, properties);
    }

    /** 创建带有公开地址配置的测试平台属性。 */
    private PlatformProperties properties(String publicBaseUrl) {
        PlatformProperties properties = new PlatformProperties();
        properties.setPublicBaseUrl(publicBaseUrl);
        return properties;
    }

    private ArticleShare share(Instant expiresAt) {
        return ArticleShare.create(ArticleShareDraft.builder()
                .platformId("platform-1").scopeType(ArticleShareScopeType.WORKSPACE_SESSION)
                .scopeId(UUID.randomUUID()).workspaceId(UUID.randomUUID())
                .sourcePath("references/design/article.md").title("文章")
                .contentSnapshot("# 正文").contentHash("hash")
                .tokenDigest("d".repeat(64)).tokenCiphertext("cipher")
                .expiresAt(expiresAt).actorId(TestIds.id(7L)).idempotencyKey("request-1").build());
    }

    private ArticleShare revokedShare() {
        ArticleShare share = share(Instant.now().plusSeconds(60));
        share.revoke();
        return share;
    }
}
