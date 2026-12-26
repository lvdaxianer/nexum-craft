package com.nexumcraft.platform.session.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.session.domain.ConversationSession;
import com.nexumcraft.platform.session.domain.ConversationSessionWorkspace;
import com.nexumcraft.platform.session.repository.ConversationSessionRepository;
import com.nexumcraft.platform.session.repository.ConversationSessionWorkspaceRepository;
import com.nexumcraft.platform.session.web.PersonalSkillSyncResponse;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(MockitoExtension.class)
class PersonalSkillSessionSyncServiceTest {
    private static final String PLATFORM_ID = "platform-1";
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID SESSION_ID = UUID.randomUUID();
    private static final UUID WORKSPACE_ID = UUID.randomUUID();

    @Mock
    private ConversationSessionRepository sessionRepository;
    @Mock
    private ConversationSessionWorkspaceRepository workspaceRepository;
    @Mock
    private PersonalSkillRuntimeSynchronizer synchronizer;
    @Mock
    private com.nexumcraft.platform.skill.service.PersonalSkillLibraryService libraryService;
    @Mock
    private com.nexumcraft.platform.skill.service.PersonalSkillVersionService versionService;
    @Mock
    private PlatformProperties platformProperties;
    @Mock
    private ConversationSession session;
    @Mock
    private ConversationSessionWorkspace workspace;
    @TempDir
    private Path platformRoot;

    private PersonalSkillSessionSyncService service;
    private AuthenticatedUser actor;

    @BeforeEach
    void setUp() {
        service = new PersonalSkillSessionSyncService(
                sessionRepository, workspaceRepository, platformProperties, synchronizer);
        actor = new AuthenticatedUser(USER_ID, PLATFORM_ID, "alice", Set.of(), Set.of());
        when(sessionRepository.findByPlatformIdAndOwnerIdAndIdForUpdate(
                PLATFORM_ID, USER_ID, SESSION_ID)).thenReturn(Optional.of(session));
        when(session.getWorkspaceId()).thenReturn(WORKSPACE_ID);
        when(session.isArchived()).thenReturn(false);
        when(workspaceRepository.findByPlatformIdAndOwnerIdAndId(
                PLATFORM_ID, USER_ID, WORKSPACE_ID)).thenReturn(Optional.of(workspace));
        when(platformProperties.getRootDirectory()).thenReturn(platformRoot.toString());
        when(workspace.getPath()).thenReturn(platformRoot.resolve("_sessions")
                .resolve(WORKSPACE_ID.toString()).toString());
    }

    @Test
    void skipsProvisionAndRuntimeWhenFingerprintMatches() {
        when(synchronizer.synchronize(any())).thenReturn(
                new PersonalSkillRuntimeSynchronizer.SyncResult("same-fingerprint", List.of(), false));

        PersonalSkillSyncResponse response = service.sync(actor, SESSION_ID);

        assertFalse(response.changed());
        verify(sessionRepository, never()).saveAndFlush(any());
    }

    @Test
    void provisionsReplacesCleansAndStoresFingerprintInOrder() {
        when(synchronizer.synchronize(any())).thenReturn(
                new PersonalSkillRuntimeSynchronizer.SyncResult(
                        "new-fingerprint", List.of("my-skill"), true));

        PersonalSkillSyncResponse response = service.sync(actor, SESSION_ID);

        assertEquals("new-fingerprint", response.fingerprint());
        assertEquals(true, response.changed());
        verify(session).recordPersonalSkillFingerprint("new-fingerprint");
        verify(session).recordPersonalSkillNames(List.of("my-skill"));
        verify(sessionRepository).saveAndFlush(session);
    }

    @Test
    void doesNotStoreFingerprintWhenRuntimeReplacementFails() {
        org.mockito.Mockito.doThrow(new ConversationSessionException(
                com.nexumcraft.platform.common.api.ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE))
                .when(synchronizer).synchronize(any());

        org.junit.jupiter.api.Assertions.assertThrows(
                RuntimeException.class, () -> service.sync(actor, SESSION_ID));

        verify(session, never()).recordPersonalSkillFingerprint(any());
        verify(sessionRepository, never()).saveAndFlush(any());
        verify(synchronizer).synchronize(any());
    }

    @Test
    void skipsRuntimeWhenTheSessionAlreadyHasTheCurrentUserSkillVersion() {
        when(session.getPersonalSkillVersion()).thenReturn(3L);
        when(session.getPersonalSkillFingerprint()).thenReturn("fingerprint-v3");
        when(versionService.currentVersion(PLATFORM_ID, USER_ID)).thenReturn(3L);
        PersonalSkillSessionSyncService versionedService = new PersonalSkillSessionSyncService(
                sessionRepository, workspaceRepository, platformProperties, synchronizer,
                libraryService, versionService);

        PersonalSkillSyncResponse response = versionedService.sync(actor, SESSION_ID);

        assertEquals(3L, response.skillVersion());
        assertFalse(response.changed());
        verify(synchronizer, never()).synchronize(any(), any());
        verify(libraryService, never()).list(any(), any());
    }
}
