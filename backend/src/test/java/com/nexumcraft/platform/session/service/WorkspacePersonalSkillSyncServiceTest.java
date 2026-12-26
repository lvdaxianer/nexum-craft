package com.nexumcraft.platform.session.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.project.domain.ProjectScenario;
import com.nexumcraft.platform.session.domain.SessionBinding;
import com.nexumcraft.platform.session.repository.SessionBindingRepository;
import com.nexumcraft.platform.session.web.WorkspacePersonalSkillSyncResponse;
import com.nexumcraft.platform.workspace.service.WorkspaceAccessPolicy;
import com.nexumcraft.platform.workspace.service.WorkspaceException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class WorkspacePersonalSkillSyncServiceTest {
    private static final String PLATFORM_ID = "platform-1";
    private static final UUID USER_ID = TestIds.id(7L);
    private static final UUID WORKSPACE_ID = TestIds.id(9L);

    @Mock
    private SessionBindingRepository bindingRepository;
    @Mock
    private WorkspaceAccessPolicy accessPolicy;
    @Mock
    private PlatformProperties platformProperties;
    @Mock
    private PersonalSkillRuntimeSynchronizer synchronizer;

    private WorkspacePersonalSkillSyncService service;
    private AuthenticatedUser actor;
    private SessionBinding binding;

    @BeforeEach
    void setUp() {
        service = new WorkspacePersonalSkillSyncService(
                bindingRepository, accessPolicy, platformProperties, synchronizer);
        actor = new AuthenticatedUser(USER_ID, PLATFORM_ID, "alice", Set.of(), Set.of());
        binding = new SessionBinding(
                PLATFORM_ID, TestIds.id(11L), WORKSPACE_ID, ProjectScenario.QA,
                "runtime-session", TestIds.id(12L), TestIds.id(13L), "{}", 0L);
        lenient().when(bindingRepository.findByPlatformIdAndWorkspaceIdForUpdate(PLATFORM_ID, WORKSPACE_ID))
                .thenReturn(Optional.of(binding));
        lenient().when(platformProperties.getRootDirectory()).thenReturn("/srv/nexum");
    }

    @Test
    void returnsWorkspaceScopedResultWhenFingerprintMatches() {
        when(synchronizer.synchronize(any())).thenReturn(
                new PersonalSkillRuntimeSynchronizer.SyncResult("same-fingerprint", List.of(), false));

        WorkspacePersonalSkillSyncResponse response = service.sync(actor, WORKSPACE_ID);

        assertEquals(WORKSPACE_ID, response.workspaceId());
        assertEquals("same-fingerprint", response.fingerprint());
        assertFalse(response.changed());
        verify(bindingRepository, never()).saveAndFlush(any());
    }

    @Test
    void resolvesWorkspacePathFromServerSideBinding() {
        when(synchronizer.synchronize(any())).thenReturn(
                new PersonalSkillRuntimeSynchronizer.SyncResult("new-fingerprint", List.of("skill"), true));

        service.sync(actor, WORKSPACE_ID);

        verify(synchronizer).synchronize(new PersonalSkillRuntimeSynchronizer.SyncTarget(
                actor, "runtime-session", null, List.of(),
                Path.of("/srv/nexum").resolve(TestIds.id(11L).toString())
                        .resolve(WORKSPACE_ID.toString()).normalize()));
        verify(bindingRepository).saveAndFlush(binding);
    }

    @Test
    void checksWorkspaceAuthorizationBeforeReadingSessionBinding() {
        doThrow(new WorkspaceException(com.nexumcraft.platform.common.api.ApiErrorCode.NOT_FOUND))
                .when(accessPolicy).requireActiveWorkspace(actor, WORKSPACE_ID);

        org.junit.jupiter.api.Assertions.assertThrows(
                WorkspaceException.class, () -> service.sync(actor, WORKSPACE_ID));

        verify(bindingRepository, never()).findByPlatformIdAndWorkspaceIdForUpdate(any(), any());
        verify(synchronizer, never()).synchronize(any());
    }
}
