package com.nexumcraft.platform.article.sharing.service;

import com.nexumcraft.platform.article.sharing.domain.ArticleShareScopeType;
import com.nexumcraft.platform.article.sharing.web.ArticleShareCreateRequest;
import com.nexumcraft.platform.article.sharing.web.ArticleShareResponse;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.session.domain.ConversationSessionStatus;
import com.nexumcraft.platform.session.domain.SessionBindingStatus;
import com.nexumcraft.platform.session.repository.ConversationSessionRepository;
import com.nexumcraft.platform.session.repository.SessionBindingRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 将 Runtime Session 的内部发布请求映射到唯一的平台会话作用域。 */
@Service
public class ArticleShareRuntimeCallbackService {
    private final ArticleShareService articleShareService;
    private final ConversationSessionRepository sessions;
    private final SessionBindingRepository bindings;
    private final WorkspaceRepository workspaces;
    private final ProjectRepository projects;
    private final PlatformProperties platformProperties;
    private final String runtimeToken;

    /** 创建 Runtime 共享回调服务。 */
    public ArticleShareRuntimeCallbackService(
            ArticleShareService articleShareService,
            ConversationSessionRepository sessions,
            SessionBindingRepository bindings,
            WorkspaceRepository workspaces,
            ProjectRepository projects,
            PlatformProperties platformProperties,
            @Value("${nexum.bridge.token:}") String runtimeToken) {
        this.articleShareService = articleShareService;
        this.sessions = sessions;
        this.bindings = bindings;
        this.workspaces = workspaces;
        this.projects = projects;
        this.platformProperties = platformProperties;
        this.runtimeToken = runtimeToken == null ? "" : runtimeToken.trim();
    }

    /** 校验服务间凭据，并按 Runtime Session ID 创建共享快照。 */
    @Transactional
    public ArticleShareResponse create(
            String authorization, String runtimeSessionId, String idempotencyKey,
            ArticleShareCreateRequest request) {
        requireAuthorized(authorization);
        String sessionId = requiredText(runtimeSessionId, "Runtime Session 标识无效", 128);
        String platformId = platformProperties.getPlatformId();

        var quick = sessions.findByPlatformIdAndRuntimeSessionId(platformId, sessionId);
        if (quick.isPresent()) {
            if (quick.get().getStatus() != ConversationSessionStatus.ACTIVE) {
                throw new ArticleShareException(ApiErrorCode.ARTICLE_SHARE_INVALID_STATE);
            }
            AuthenticatedUser actor = runtimeActor(quick.get().getOwnerId());
            return articleShareService.create(
                    actor, ArticleShareScopeType.QUICK_SESSION, quick.get().getId(), request, idempotencyKey);
        }

        var binding = bindings.findByPlatformIdAndSessionId(platformId, sessionId)
                .orElseThrow(() -> new ArticleShareException(ApiErrorCode.ARTICLE_SHARE_NOT_FOUND));
        if (binding.getStatus() != SessionBindingStatus.ACTIVE) {
            throw new ArticleShareException(ApiErrorCode.ARTICLE_SHARE_INVALID_STATE);
        }
        var workspace = workspaces.findByPlatformIdAndId(platformId, binding.getWorkspaceId())
                .orElseThrow(() -> new ArticleShareException(ApiErrorCode.ARTICLE_SHARE_NOT_FOUND));
        var project = projects.findByPlatformIdAndIdAndDeletedFalse(platformId, workspace.getProjectId())
                .orElseThrow(() -> new ArticleShareException(ApiErrorCode.ARTICLE_SHARE_NOT_FOUND));
        if (project.getOwnerId() == null) {
            throw new ArticleShareException(ApiErrorCode.ARTICLE_SHARE_NOT_FOUND);
        }
        return articleShareService.create(
                runtimeActor(project.getOwnerId()), ArticleShareScopeType.WORKSPACE_SESSION,
                workspace.getId(), request, idempotencyKey);
    }

    private AuthenticatedUser runtimeActor(java.util.UUID ownerId) {
        return new AuthenticatedUser(ownerId, platformProperties.getPlatformId(), "runtime", Set.of(), Set.of());
    }

    private void requireAuthorized(String authorization) {
        String expected = "Bearer " + runtimeToken;
        String candidate = authorization == null ? "" : authorization.trim();
        if (runtimeToken.isEmpty() || !MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), candidate.getBytes(StandardCharsets.UTF_8))) {
            throw new ArticleShareException(ApiErrorCode.UNAUTHORIZED, Map.of());
        }
    }

    private String requiredText(String value, String message, int maxLength) {
        if (value == null || value.isBlank() || value.trim().length() > maxLength) {
            throw new ArticleShareException(ApiErrorCode.VALIDATION_ERROR, Map.of("runtimeSessionId", message));
        }
        return value.trim();
    }

}
