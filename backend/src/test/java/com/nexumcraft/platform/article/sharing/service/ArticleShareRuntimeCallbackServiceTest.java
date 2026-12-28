package com.nexumcraft.platform.article.sharing.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.article.sharing.domain.ArticleShareScopeType;
import com.nexumcraft.platform.article.sharing.repository.ArticleShareRepository;
import com.nexumcraft.platform.article.sharing.web.ArticleShareCreateRequest;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.session.domain.ConversationSession;
import com.nexumcraft.platform.session.domain.ConversationSessionStatus;
import com.nexumcraft.platform.session.repository.ConversationSessionRepository;
import com.nexumcraft.platform.session.repository.SessionBindingRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** 验证 Runtime 回调只能从已登记的 Runtime Session 推导分享作用域。 */
class ArticleShareRuntimeCallbackServiceTest {
    @Test
    void mapsQuickRuntimeSessionToItsOwnerAndScope() {
        ArticleShareService shares = mock(ArticleShareService.class);
        ConversationSessionRepository sessions = mock(ConversationSessionRepository.class);
        ConversationSession session = mock(ConversationSession.class);
        UUID sessionId = UUID.randomUUID();
        UUID ownerId = TestIds.id(7L);
        when(session.getId()).thenReturn(sessionId);
        when(session.getOwnerId()).thenReturn(ownerId);
        when(session.getStatus()).thenReturn(ConversationSessionStatus.ACTIVE);
        when(sessions.findByPlatformIdAndRuntimeSessionId("platform-1", "runtime-session-1"))
                .thenReturn(Optional.of(session));
        PlatformProperties properties = new PlatformProperties();
        properties.setPlatformId("platform-1");
        ArticleShareRuntimeCallbackService service = new ArticleShareRuntimeCallbackService(
                shares, sessions, mock(SessionBindingRepository.class), mock(WorkspaceRepository.class),
                mock(ProjectRepository.class), properties, "runtime-token");
        ArticleShareCreateRequest request = new ArticleShareCreateRequest("article.md", "文章");

        service.create("Bearer runtime-token", "runtime-session-1", "request-1", request);

        verify(shares).create(any(AuthenticatedUser.class), eq(ArticleShareScopeType.QUICK_SESSION),
                eq(sessionId), eq(request), eq("request-1"));
    }

    @Test
    void rejectsMissingServiceCredentialBeforeResolvingSession() {
        ConversationSessionRepository sessions = mock(ConversationSessionRepository.class);
        PlatformProperties properties = new PlatformProperties();
        properties.setPlatformId("platform-1");
        ArticleShareRuntimeCallbackService service = new ArticleShareRuntimeCallbackService(
                mock(ArticleShareService.class), sessions, mock(SessionBindingRepository.class),
                mock(WorkspaceRepository.class), mock(ProjectRepository.class), properties, "runtime-token");

        assertThatThrownBy(() -> service.create(
                "Bearer wrong-token", "runtime-session-1", "request-1",
                new ArticleShareCreateRequest("article.md", "")))
                .isInstanceOf(ArticleShareException.class)
                .extracting("errorCode").isEqualTo(ApiErrorCode.UNAUTHORIZED);
        verify(sessions, never()).findByPlatformIdAndRuntimeSessionId(any(), any());
    }
}
