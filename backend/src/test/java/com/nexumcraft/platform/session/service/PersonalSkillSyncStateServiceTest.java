package com.nexumcraft.platform.session.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.session.domain.ConversationSession;
import com.nexumcraft.platform.session.domain.ConversationSessionWorkspace;
import com.nexumcraft.platform.session.domain.SessionBinding;
import com.nexumcraft.platform.session.repository.ConversationSessionRepository;
import com.nexumcraft.platform.session.repository.ConversationSessionWorkspaceRepository;
import com.nexumcraft.platform.session.repository.SessionBindingRepository;
import com.nexumcraft.platform.skill.service.PersonalSkillVersionService;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PersonalSkillSyncStateServiceTest {
    private final AuthenticatedUser actor = new AuthenticatedUser(
            TestIds.id(7L), "platform-1", "operator", Set.of(), Set.of());
    private final ConversationSessionRepository sessionRepository = mock(ConversationSessionRepository.class);
    private final ConversationSessionWorkspaceRepository workspaceRepository =
            mock(ConversationSessionWorkspaceRepository.class);
    private final SessionBindingRepository bindingRepository = mock(SessionBindingRepository.class);
    private final PersonalSkillVersionService versionService = mock(PersonalSkillVersionService.class);
    private final ConversationSession session = mock(ConversationSession.class);
    private final ConversationSessionWorkspace workspace = mock(ConversationSessionWorkspace.class);
    private final SessionBinding binding = mock(SessionBinding.class);
    private PersonalSkillSyncStateService service;

    @BeforeEach
    void setUp() {
        service = new PersonalSkillSyncStateService(
                sessionRepository, workspaceRepository, bindingRepository, versionService);
        when(sessionRepository.findByPlatformIdAndOwnerIdAndId(
                actor.platformId(), actor.id(), TestIds.id(41L))).thenReturn(Optional.of(session));
        when(session.getWorkspaceId()).thenReturn(TestIds.id(42L));
        when(session.getRuntimeSessionId()).thenReturn("runtime-1");
        when(session.getPersonalSkillNames()).thenReturn(List.of());
        when(workspaceRepository.findByPlatformIdAndOwnerIdAndId(
                actor.platformId(), actor.id(), TestIds.id(42L))).thenReturn(Optional.of(workspace));
        when(workspace.getPath()).thenReturn("/tmp/workspace");
        when(bindingRepository.findByPlatformIdAndWorkspaceId(
                actor.platformId(), TestIds.id(42L))).thenReturn(Optional.of(binding));
    }

    @Test
    void readsQuickSessionSnapshotWithoutDatabaseWriteLock() {
        service.loadQuickSession(actor, TestIds.id(41L));

        verify(sessionRepository).findByPlatformIdAndOwnerIdAndId(
                actor.platformId(), actor.id(), TestIds.id(41L));
        verify(sessionRepository, never()).saveAndFlush(session);
    }

    @Test
    void readsWorkspaceSnapshotWithoutDatabaseWriteLock() {
        service.loadWorkspaceSession(actor, TestIds.id(42L));

        verify(bindingRepository).findByPlatformIdAndWorkspaceId(actor.platformId(), TestIds.id(42L));
        verify(bindingRepository, never()).saveAndFlush(binding);
    }

    @Test
    void writesQuickSnapshotWithConditionalUpdateAfterVersionCheck() {
        PersonalSkillRuntimeSynchronizer.SyncResult result =
                new PersonalSkillRuntimeSynchronizer.SyncResult(
                        "fingerprint-v3", List.of("skill-a", "skill-b"), true);
        when(versionService.currentVersion(actor.platformId(), actor.id())).thenReturn(3L);
        when(sessionRepository.updatePersonalSkillSnapshot(
                actor.platformId(), actor.id(), TestIds.id(41L), 3L,
                "fingerprint-v3", "skill-a\u001fskill-b")).thenReturn(1);

        assertThat(service.saveQuickSession(actor, TestIds.id(41L), 3L, result)).isTrue();
        verify(sessionRepository).updatePersonalSkillSnapshot(
                actor.platformId(), actor.id(), TestIds.id(41L), 3L,
                "fingerprint-v3", "skill-a\u001fskill-b");
        verify(sessionRepository, never()).saveAndFlush(session);
    }

    @Test
    void rejectsQuickSnapshotWhenUserSkillVersionChanged() {
        PersonalSkillRuntimeSynchronizer.SyncResult result =
                new PersonalSkillRuntimeSynchronizer.SyncResult(
                        "fingerprint-v3", List.of("skill-a"), true);
        when(versionService.currentVersion(actor.platformId(), actor.id())).thenReturn(4L);

        assertThat(service.saveQuickSession(actor, TestIds.id(41L), 3L, result)).isFalse();
        verify(sessionRepository, never()).updatePersonalSkillSnapshot(
                actor.platformId(), actor.id(), TestIds.id(41L), 3L,
                "fingerprint-v3", "skill-a");
    }
}
