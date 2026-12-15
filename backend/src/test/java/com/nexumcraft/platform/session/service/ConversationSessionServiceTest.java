package com.nexumcraft.platform.session.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.session.domain.ConversationSession;
import com.nexumcraft.platform.session.domain.ConversationSessionWorkspace;
import com.nexumcraft.platform.session.repository.ConversationSessionRepository;
import com.nexumcraft.platform.session.repository.ConversationSessionTagRepository;
import com.nexumcraft.platform.session.repository.ConversationSessionWorkspaceRepository;
import com.nexumcraft.platform.session.repository.ConversationTagRepository;
import com.nexumcraft.platform.session.web.ConversationSessionCreateRequest;
import com.nexumcraft.platform.session.web.ConversationSessionResponse;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ConversationSessionServiceTest {
    private final AuthenticatedUser actor = new AuthenticatedUser(
            TestIds.id(7L), "platform-1", "operator", Set.of(), Set.of());
    private final ConversationSessionRepository sessionRepository = mock(ConversationSessionRepository.class);
    private final ConversationSessionWorkspaceRepository workspaceRepository =
            mock(ConversationSessionWorkspaceRepository.class);
    private final ConversationTagRepository tagRepository = mock(ConversationTagRepository.class);
    private final ConversationSessionTagRepository sessionTagRepository =
            mock(ConversationSessionTagRepository.class);
    private final ConversationSessionRuntimeProvisioner runtimeProvisioner =
            mock(ConversationSessionRuntimeProvisioner.class);
    private final ConversationSessionService service = new ConversationSessionService(
            sessionRepository, workspaceRepository, tagRepository, sessionTagRepository, runtimeProvisioner);

    @Test
    void repeatedCreateWithSameKeyReturnsTheOriginalSession() {
        UUID sessionId = TestIds.id(11L);
        ConversationSession existing = mock(ConversationSession.class);
        when(existing.getId()).thenReturn(sessionId);
        when(existing.getOwnerId()).thenReturn(actor.id());
        when(existing.getPlatformId()).thenReturn(actor.platformId());
        when(existing.getIdempotencyKey()).thenReturn("create-1");
        when(existing.getRequestFingerprint()).thenReturn(
                "87c2030dde5c22b42b77653528d5b51cd7cb14fde0cf1b3236c158529097bdad");
        when(sessionRepository.findByPlatformIdAndOwnerIdAndIdempotencyKey(
                actor.platformId(), actor.id(), "create-1")).thenReturn(Optional.of(existing));
        when(sessionTagRepository.findTagIdsBySessionId(sessionId)).thenReturn(Set.of());

        ConversationSessionResponse response = service.create(
                actor, new ConversationSessionCreateRequest(null, null, null), "create-1");

        assertThat(response.id()).isEqualTo(sessionId);
        verify(runtimeProvisioner, never()).provision(any(), any(), any());
        verify(workspaceRepository, never()).saveAndFlush(any());
    }

    @Test
    void createCompensatesWorkspaceWhenRuntimeProvisioningFails() {
        ConversationSessionWorkspace workspace = mock(ConversationSessionWorkspace.class);
        UUID workspaceId = TestIds.id(12L);
        when(workspace.getId()).thenReturn(workspaceId);
        when(sessionRepository.findByPlatformIdAndOwnerIdAndIdempotencyKey(
                actor.platformId(), actor.id(), "create-2")).thenReturn(Optional.empty());
        when(workspaceRepository.saveAndFlush(any())).thenReturn(workspace);
        when(runtimeProvisioner.provision(any(), eq(workspace), any()))
                .thenThrow(new ConversationSessionException(
                        com.nexumcraft.platform.common.api.ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE));

        assertThatThrownBy(() -> service.create(
                actor, new ConversationSessionCreateRequest(null, null, null), "create-2"))
                .isInstanceOf(ConversationSessionException.class);

        verify(runtimeProvisioner).cleanup(actor, workspace, null);
        verify(workspaceRepository).delete(workspace);
        verify(sessionRepository, never()).saveAndFlush(any(ConversationSession.class));
    }

    @Test
    void rejectsSessionThatBelongsToAnotherUser() {
        UUID sessionId = TestIds.id(13L);
        when(sessionRepository.findByPlatformIdAndOwnerIdAndId(actor.platformId(), actor.id(), sessionId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(actor, sessionId))
                .isInstanceOf(ConversationSessionException.class);
    }
}
