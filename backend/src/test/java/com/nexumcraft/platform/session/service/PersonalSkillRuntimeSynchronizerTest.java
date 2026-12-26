package com.nexumcraft.platform.session.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.skill.service.PersonalSkillLibraryService;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** 验证个人 Skill Runtime 对账器的指纹、空集合和失败恢复语义。 */
@ExtendWith(MockitoExtension.class)
class PersonalSkillRuntimeSynchronizerTest {
    private static final String PLATFORM_ID = "platform-1";
    private static final Path WORKSPACE_DIRECTORY = Path.of("/srv/nexum/project/workspace");

    @Mock
    private PersonalSkillLibraryService libraryService;
    @Mock
    private PersonalSkillFingerprintService fingerprintService;
    @Mock
    private PersonalSkillWorkspaceProvisioner provisioner;
    @Mock
    private NexumSkillGateway gateway;

    private PersonalSkillRuntimeSynchronizer synchronizer;
    private AuthenticatedUser actor;

    @BeforeEach
    void setUp() {
        synchronizer = new PersonalSkillRuntimeSynchronizer(
                libraryService, fingerprintService, provisioner, gateway);
        actor = new AuthenticatedUser(TestIds.id(7L), PLATFORM_ID, "alice", Set.of(), Set.of());
    }

    @Test
    void skipsRuntimeAndProvisioningWhenFingerprintMatches() {
        when(libraryService.list(PLATFORM_ID, actor.id())).thenReturn(List.of());
        when(fingerprintService.calculate(List.of())).thenReturn("same");

        PersonalSkillRuntimeSynchronizer.SyncResult result = synchronizer.synchronize(
                new PersonalSkillRuntimeSynchronizer.SyncTarget(
                        actor, "runtime-1", "same", List.of("old"), WORKSPACE_DIRECTORY));

        assertFalse(result.changed());
        assertEquals(List.of("old"), result.skillNames());
        verify(provisioner, never()).provision(any(), any());
        verify(gateway, never()).replacePersonalSessionSkills(any(), any(), any());
    }

    @Test
    void replacesAndCleansPreviousSkillsWhenPersonalLibraryBecomesEmpty() {
        when(libraryService.list(PLATFORM_ID, actor.id())).thenReturn(List.of());
        when(fingerprintService.calculate(List.of())).thenReturn("empty");
        when(provisioner.provision(eq(WORKSPACE_DIRECTORY), any())).thenReturn(List.of());

        PersonalSkillRuntimeSynchronizer.SyncResult result = synchronizer.synchronize(
                new PersonalSkillRuntimeSynchronizer.SyncTarget(
                        actor, "runtime-1", "old", List.of("old"), WORKSPACE_DIRECTORY));

        assertTrue(result.changed());
        assertEquals(List.of(), result.skillNames());
        verify(gateway).replacePersonalSessionSkills("runtime-1", List.of("old"), List.of());
        verify(provisioner).cleanupStale(WORKSPACE_DIRECTORY, List.of());
    }

    @Test
    void leavesCleanupAndSnapshotToCallerWhenRuntimeReplacementFails() {
        when(libraryService.list(PLATFORM_ID, actor.id())).thenReturn(List.of());
        when(fingerprintService.calculate(List.of())).thenReturn("new");
        when(provisioner.provision(eq(WORKSPACE_DIRECTORY), any())).thenReturn(List.of());
        doThrow(new ConversationSessionException(
                com.nexumcraft.platform.common.api.ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE))
                .when(gateway).replacePersonalSessionSkills(any(), any(), any());

        org.junit.jupiter.api.Assertions.assertThrows(RuntimeException.class, () -> synchronizer.synchronize(
                new PersonalSkillRuntimeSynchronizer.SyncTarget(
                        actor, "runtime-1", "old", List.of("old"), WORKSPACE_DIRECTORY)));

        verify(provisioner, never()).cleanupStale(any(), any());
    }
}
