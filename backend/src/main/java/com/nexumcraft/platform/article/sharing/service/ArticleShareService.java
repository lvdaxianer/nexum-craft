package com.nexumcraft.platform.article.sharing.service;

import com.nexumcraft.platform.article.sharing.domain.ArticleShare;
import com.nexumcraft.platform.article.sharing.domain.ArticleShareDraft;
import com.nexumcraft.platform.article.sharing.domain.ArticleShareScopeType;
import com.nexumcraft.platform.article.sharing.domain.ArticleShareStatus;
import com.nexumcraft.platform.article.sharing.repository.ArticleShareRepository;
import com.nexumcraft.platform.article.sharing.web.ArticleShareCreateRequest;
import com.nexumcraft.platform.article.sharing.web.ArticleSharePageResponse;
import com.nexumcraft.platform.article.sharing.web.ArticleSharePublicResponse;
import com.nexumcraft.platform.article.sharing.web.ArticleShareResponse;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.session.domain.ConversationSessionStatus;
import com.nexumcraft.platform.session.repository.ConversationSessionRepository;
import com.nexumcraft.platform.session.repository.ConversationSessionWorkspaceRepository;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.service.WorkspaceAccessPolicy;
import com.nexumcraft.platform.workspace.service.WorkspacePathBoundary;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 统一管理快速会话和项目工作区会话的文章共享生命周期。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
@Service
public class ArticleShareService {
    private static final int MAX_PAGE_SIZE = 100;
    private static final Duration DEFAULT_SHARE_TTL = Duration.ofDays(7);
    private static final String SHARE_PATH = "/share/articles/";

    private final ArticleShareRepository repository;
    private final ConversationSessionRepository sessions;
    private final ConversationSessionWorkspaceRepository quickWorkspaces;
    private final WorkspaceAccessPolicy workspaceAccessPolicy;
    private final WorkspaceMarkdownSnapshotService snapshotService;
    private final ArticleShareTokenCipher tokenCipher;
    private final PlatformProperties platformProperties;

    /** 创建文章共享生命周期服务。 */
    public ArticleShareService(
            ArticleShareRepository repository,
            ConversationSessionRepository sessions,
            ConversationSessionWorkspaceRepository quickWorkspaces,
            WorkspaceAccessPolicy workspaceAccessPolicy,
            WorkspaceMarkdownSnapshotService snapshotService,
            ArticleShareTokenCipher tokenCipher,
            PlatformProperties platformProperties) {
        this.repository = repository;
        this.sessions = sessions;
        this.quickWorkspaces = quickWorkspaces;
        this.workspaceAccessPolicy = workspaceAccessPolicy;
        this.snapshotService = snapshotService;
        this.tokenCipher = tokenCipher;
        this.platformProperties = platformProperties;
    }

    /** 创建当前授权会话中的文章共享快照。 */
    @Transactional
    public ArticleShareResponse create(
            AuthenticatedUser actor, ArticleShareScopeType scopeType, UUID scopeId,
            ArticleShareCreateRequest request, String idempotencyKey) {
        String key = requireKey(idempotencyKey);
        ScopeContext scope = resolveScope(actor, scopeType, scopeId);
        WorkspaceArticleSnapshot snapshot = snapshotService.snapshot(
                scope.root(), request.sourcePath(), request.title());
        var existing = repository
                .findByPlatformIdAndScopeTypeAndScopeIdAndSourcePathAndContentHashAndIdempotencyKey(
                        actor.platformId(), scopeType, scopeId, snapshot.sourcePath(), snapshot.contentHash(), key);
        if (existing.isPresent()) return toResponse(existing.get());
        String token = tokenCipher.issue();
        ArticleShare share = ArticleShare.create(ArticleShareDraft.builder()
                .platformId(actor.platformId()).scopeType(scopeType).scopeId(scopeId)
                .workspaceId(scope.workspaceId()).sourcePath(snapshot.sourcePath())
                .title(snapshot.title()).contentSnapshot(snapshot.content())
                .fileName(snapshot.fileName()).contentType(snapshot.contentType())
                .previewKind(snapshot.previewKind()).contentEncoding(snapshot.contentEncoding())
                .fileSize(snapshot.byteSize())
                .contentHash(snapshot.contentHash()).tokenDigest(tokenCipher.digest(token))
                .tokenCiphertext(tokenCipher.encrypt(token)).expiresAt(Instant.now().plus(DEFAULT_SHARE_TTL))
                .actorId(actor.id()).idempotencyKey(key).build());
        return toResponse(repository.saveAndFlush(share));
    }

    /** 查询当前授权会话的共享地址分页。 */
    @Transactional(readOnly = true)
    public ArticleSharePageResponse list(
            AuthenticatedUser actor, ArticleShareScopeType scopeType, UUID scopeId,
            int page, int pageSize) {
        resolveScope(actor, scopeType, scopeId);
        int safePage = Math.max(page, 1);
        int safeSize = Math.min(Math.max(pageSize, 1), MAX_PAGE_SIZE);
        Page<ArticleShare> result = repository
                .findByPlatformIdAndScopeTypeAndScopeIdOrderByCreatedAtDesc(
                        actor.platformId(), scopeType, scopeId, PageRequest.of(safePage - 1, safeSize));
        return new ArticleSharePageResponse(result.getContent().stream().map(this::toResponse).toList(),
                safePage, safeSize, result.getTotalElements(), result.getTotalPages(), result.hasNext());
    }

    /** 撤销当前授权会话中的共享地址。 */
    @Transactional
    public ArticleShareResponse revoke(
            AuthenticatedUser actor, ArticleShareScopeType scopeType, UUID scopeId, UUID shareId) {
        resolveScope(actor, scopeType, scopeId);
        ArticleShare share = repository
                .findByPlatformIdAndScopeTypeAndScopeIdAndId(
                        actor.platformId(), scopeType, scopeId, shareId)
                .orElseThrow(() -> new ArticleShareException(ApiErrorCode.ARTICLE_SHARE_NOT_FOUND));
        share.revoke();
        return toResponse(repository.saveAndFlush(share));
    }

    /** 按 bearer token 读取匿名公开快照。 */
    @Transactional(readOnly = true)
    public ArticleSharePublicResponse publicRead(String token) {
        ArticleShare share = activeShare(token);
        String content = "UTF8".equals(share.getContentEncoding()) ? share.getContentSnapshot() : null;
        return new ArticleSharePublicResponse(
                share.getTitle(), content, share.getExpiresAt(), share.getFileName(),
                share.getContentType(), share.getPreviewKind(), share.getFileSize(), publicDownloadUrl(token));
    }

    /** 按 bearer token 返回已发布文件的原始字节。 */
    @Transactional(readOnly = true)
    public ArticleShareDownload download(String token) {
        ArticleShare share = activeShare(token);
        byte[] bytes;
        try {
            bytes = "BASE64".equals(share.getContentEncoding())
                    ? Base64.getDecoder().decode(share.getContentSnapshot())
                    : share.getContentSnapshot().getBytes(StandardCharsets.UTF_8);
        } catch (IllegalArgumentException exception) {
            throw new ArticleShareException(ApiErrorCode.ARTICLE_SHARE_CONTENT_INVALID);
        }
        return new ArticleShareDownload(share.getFileName(), share.getContentType(), bytes);
    }

    private ScopeContext resolveScope(
            AuthenticatedUser actor, ArticleShareScopeType scopeType, UUID scopeId) {
        if (scopeType == ArticleShareScopeType.QUICK_SESSION) return resolveQuickScope(actor, scopeId);
        if (scopeType == ArticleShareScopeType.WORKSPACE_SESSION) {
            WorkspaceConfiguration workspace = workspaceAccessPolicy.requireActiveWorkspace(actor, scopeId);
            return new ScopeContext(scopeId, Path.of(workspace.getPath()));
        }
        throw new ArticleShareException(ApiErrorCode.ARTICLE_SHARE_NOT_FOUND);
    }

    private ScopeContext resolveQuickScope(AuthenticatedUser actor, UUID scopeId) {
        var session = sessions.findByPlatformIdAndOwnerIdAndId(actor.platformId(), actor.id(), scopeId)
                .orElseThrow(() -> new ArticleShareException(ApiErrorCode.ARTICLE_SHARE_NOT_FOUND));
        if (session.getStatus() != ConversationSessionStatus.ACTIVE) {
            throw new ArticleShareException(ApiErrorCode.ARTICLE_SHARE_INVALID_STATE);
        }
        var workspace = quickWorkspaces.findByPlatformIdAndOwnerIdAndId(
                        actor.platformId(), actor.id(), session.getWorkspaceId())
                .orElseThrow(() -> new ArticleShareException(ApiErrorCode.ARTICLE_SHARE_NOT_FOUND));
        return new ScopeContext(session.getWorkspaceId(), resolveQuickWorkspaceRoot(workspace));
    }

    private Path resolveQuickWorkspaceRoot(
            com.nexumcraft.platform.session.domain.ConversationSessionWorkspace workspace) {
        String storedPath = workspace.getPath();
        if (storedPath == null || storedPath.isBlank()) return null;
        try {
            Path stored = Path.of(storedPath);
            if (!storedPath.startsWith("_pending/")) return stored;
            Path managed = new WorkspacePathBoundary(platformProperties.getRootDirectory())
                    .sessionDirectory(workspace.getId().toString());
            return Files.isDirectory(managed) ? managed : stored;
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private ArticleShareResponse toResponse(ArticleShare share) {
        String token = share.getTokenCiphertext().map(tokenCipher::decrypt).orElseThrow(this::tokenInvalid);
        return new ArticleShareResponse(share.getId(), share.getTitle(), share.getSourcePath(),
                publicUrl(token), share.getExpiresAt(), share.getStatus(), share.getCreatedAt(),
                share.getRevokedAt().orElse(null));
    }

    private String publicUrl(String token) {
        String base = platformProperties.getPublicBaseUrl();
        if (base == null || base.isBlank()) throw new ArticleShareException(ApiErrorCode.INTERNAL_ERROR);
        return base.replaceAll("/+$", "") + SHARE_PATH + token;
    }

    private String publicDownloadUrl(String token) {
        String base = platformProperties.getPublicBaseUrl();
        if (base == null || base.isBlank()) throw new ArticleShareException(ApiErrorCode.INTERNAL_ERROR);
        return base.replaceAll("/+$", "") + "/api/v1/public/article-shares/" + token + "/download";
    }

    private ArticleShare activeShare(String token) {
        if (token == null || token.isBlank()) throw tokenInvalid();
        return repository.findByPlatformIdAndTokenDigest(
                        platformProperties.getPlatformId(), tokenCipher.digest(token))
                .filter(item -> item.isAccessibleAt(Instant.now()))
                .orElseThrow(this::tokenInvalid);
    }

    private String requireKey(String key) {
        if (key == null || key.isBlank() || key.trim().length() > 128) {
            throw new ArticleShareException(ApiErrorCode.VALIDATION_ERROR, Map.of("idempotencyKey", "必填"));
        }
        return key.trim();
    }

    private ArticleShareException tokenInvalid() {
        return new ArticleShareException(ApiErrorCode.ARTICLE_SHARE_TOKEN_INVALID);
    }

    private record ScopeContext(UUID workspaceId, Path root) {
    }
}
