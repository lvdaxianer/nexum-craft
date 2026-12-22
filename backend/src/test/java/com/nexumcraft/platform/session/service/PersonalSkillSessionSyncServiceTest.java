package com.nexumcraft.platform.session.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.session.domain.ConversationSession;
import com.nexumcraft.platform.session.domain.ConversationSessionWorkspace;
import com.nexumcraft.platform.session.repository.ConversationSessionRepository;
import com.nexumcraft.platform.session.repository.ConversationSessionWorkspaceRepository;
import com.nexumcraft.platform.session.web.PersonalSkillSyncResponse;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.service.PersonalSkillLibraryService;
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
    private PersonalSkillLibraryService libraryService;
    @Mock
    private PersonalSkillFingerprintService fingerprintService;
    @Mock
    private PersonalSkillWorkspaceProvisioner provisioner;
    @Mock
    private NexumSkillGateway gateway;
    @Mock
    private PlatformProperties platformProperties;
    @Mock
    private ConversationSession session;
    @Mock
    private ConversationSessionWorkspace workspace;
    @Mock
    private SkillResource skill;

    @TempDir
    private Path platformRoot;

    private PersonalSkillSessionSyncService service;
    private AuthenticatedUser actor;

    @BeforeEach
    void setUp() {
        service = new PersonalSkillSessionSyncService(
                sessionRepository, workspaceRepository, libraryService, fingerprintService,
                provisioner, gateway, platformProperties);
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
        when(libraryService.list(PLATFORM_ID, USER_ID)).thenReturn(List.of());
        when(fingerprintService.calculate(List.of())).thenReturn("same-fingerprint");
        when(session.getPersonalSkillFingerprint()).thenReturn("same-fingerprint");

        PersonalSkillSyncResponse response = service.sync(actor, SESSION_ID);

        assertFalse(response.changed());
        verify(provisioner, never()).provision(any(), any());
        verify(gateway, never()).replacePersonalSessionSkills(any(), any(), any());
    }

    @Test
    void provisionsReplacesCleansAndStoresFingerprintInOrder() {
        when(session.getRuntimeSessionId()).thenReturn("runtime-session");
        when(session.getPersonalSkillNames()).thenReturn(List.of("old-skill"));
        when(skill.getId()).thenReturn(UUID.randomUUID());
        when(skill.getName()).thenReturn("my-skill");
        when(skill.getVersion()).thenReturn(2L);
        when(skill.getObjectKey()).thenReturn("skills/object.zip");
        when(libraryService.list(PLATFORM_ID, USER_ID)).thenReturn(List.of(skill));
        when(fingerprintService.calculate(List.of(skill))).thenReturn("new-fingerprint");
        when(session.getPersonalSkillFingerprint()).thenReturn("old-fingerprint");
        Path skillDirectory = platformRoot.resolve("_sessions").resolve(WORKSPACE_ID.toString())
                .resolve(".nexum/skills/personal/my-skill");
        when(provisioner.provision(any(), any())).thenReturn(List.of(
                new PersonalSkillWorkspaceProvisioner.ProvisionedPersonalSkill(
                        "my-skill", skillDirectory)));

        PersonalSkillSyncResponse response = service.sync(actor, SESSION_ID);

        assertEquals("new-fingerprint", response.fingerprint());
        assertEquals(true, response.changed());
        verify(gateway).replacePersonalSessionSkills(eq("runtime-session"), eq(List.of("old-skill")), any());
        verify(provisioner).cleanupStale(eq(Path.of(workspace.getPath())), any());
        verify(session).recordPersonalSkillFingerprint("new-fingerprint");
        verify(session).recordPersonalSkillNames(List.of("my-skill"));
        verify(sessionRepository).saveAndFlush(session);
    }

    @Test
    void doesNotStoreFingerprintWhenRuntimeReplacementFails() {
        when(session.getRuntimeSessionId()).thenReturn("runtime-session");
        when(libraryService.list(PLATFORM_ID, USER_ID)).thenReturn(List.of());
        when(fingerprintService.calculate(List.of())).thenReturn("new-fingerprint");
        when(session.getPersonalSkillFingerprint()).thenReturn("old-fingerprint");
        org.mockito.Mockito.doThrow(new ConversationSessionException(
                ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE))
                .when(gateway).replacePersonalSessionSkills(any(), any(), any());

        org.junit.jupiter.api.Assertions.assertThrows(
                RuntimeException.class, () -> service.sync(actor, SESSION_ID));

        verify(session, never()).recordPersonalSkillFingerprint(any());
        verify(sessionRepository, never()).saveAndFlush(any());
        verify(provisioner, never()).cleanupStale(any(), any());
    }
}
