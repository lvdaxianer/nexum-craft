package com.nexumcraft.platform.session.service;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.model.repository.ModelConfigurationRepository;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.project.service.ProjectTemplateSessionProvisioner;
import com.nexumcraft.platform.project.service.ProjectRepositoryConfigurationService;
import com.nexumcraft.platform.session.repository.SessionBindingRepository;
import com.nexumcraft.platform.session.domain.SessionBinding;
import com.nexumcraft.platform.project.domain.ProjectScenario;
import java.util.Optional;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.service.WorkspaceAccessPolicy;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SessionBindingServiceTest {
    private final AuthenticatedUser actor = new AuthenticatedUser(
            TestIds.id(7L), "platform-1", "operator", Set.of(), Set.of());
    private final UUID workspaceId = TestIds.id(9L);
    private final SessionBindingRepository bindingRepository = mock(SessionBindingRepository.class);
    private final WorkspaceAccessPolicy accessPolicy = mock(WorkspaceAccessPolicy.class);
    private final SessionBindingService service = new SessionBindingService(
            mock(PlatformProperties.class),
            mock(ProjectRepository.class),
            mock(WorkspaceRepository.class),
            mock(ModelConfigurationRepository.class),
            bindingRepository,
            accessPolicy,
            mock(ProjectTemplateSessionProvisioner.class),
            mock(ProjectRepositoryConfigurationService.class),
            mock(NexumSessionGateway.class));

    @Test
    void recordsEventSequenceWithAtomicRepositoryUpdate() {
        when(bindingRepository.advanceEventSequence(actor.platformId(), workspaceId, 19L))
                .thenReturn(1);

        service.recordEventSequence(actor, workspaceId, 19L);

        verify(accessPolicy).requireActiveWorkspace(actor, workspaceId);
        verify(bindingRepository).advanceEventSequence(actor.platformId(), workspaceId, 19L);
        verify(bindingRepository, never()).findByPlatformIdAndWorkspaceId(actor.platformId(), workspaceId);
        verify(bindingRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void restoresArchivedBindingAndPersistsActiveState() {
        SessionBinding binding = new SessionBinding(
                actor.platformId(), TestIds.id(11L), workspaceId, ProjectScenario.QA,
                "session-1", TestIds.id(12L), TestIds.id(13L), "{}", 0L);
        binding.archive();
        when(bindingRepository.findByPlatformIdAndWorkspaceId(actor.platformId(), workspaceId))
                .thenReturn(Optional.of(binding));
        when(bindingRepository.save(binding)).thenReturn(binding);

        SessionBinding restored = service.restore(actor, workspaceId);

        org.assertj.core.api.Assertions.assertThat(restored.getStatus())
                .isEqualTo(com.nexumcraft.platform.session.domain.SessionBindingStatus.ACTIVE);
        verify(accessPolicy).requireActiveWorkspace(actor, workspaceId);
        verify(bindingRepository).save(binding);
    }
}
