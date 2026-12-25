package com.nexumcraft.platform.project.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.identity.service.GitCredentialMaterial;
import com.nexumcraft.platform.identity.service.GitCredentialService;
import com.nexumcraft.platform.identity.domain.GitCredentialType;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.domain.ProjectRepositoryConfiguration;
import com.nexumcraft.platform.project.domain.ProjectRepositoryPreparationStatus;
import com.nexumcraft.platform.project.repository.ProjectRepositoryConfigurationRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GitSourcePreparationServiceTest {
    private static final UUID USER_ID = UUID.fromString("018f2a6e-6a26-7b6e-8c50-5b1b3e65c9ef");
    private static final AuthenticatedUser ACTOR = new AuthenticatedUser(
            USER_ID, "platform-1", "alice", Set.of(), Set.of());

    @Mock
    private ProjectRepositoryConfigurationRepository repository;

    @Mock
    private GitCredentialService credentialService;

    @Mock
    private GitCloneExecutor cloneExecutor;

    @TempDir
    private Path workspace;

    @Test
    void retriesOnlyFailedRepositoriesAndKeepsReadyRepositoriesUntouched() throws Exception {
        ProjectRepositoryConfiguration ready = configuration("frontend");
        ready.markReady();
        ProjectRepositoryConfiguration failed = configuration("backend");
        failed.markFailed("GIT_AUTH_FAILED", "Git authentication failed", true);
        when(repository.findByPlatformIdAndProjectIdOrderBySortOrderAscIdAsc(
                "platform-1", PROJECT_ID)).thenReturn(List.of(ready, failed));
        when(credentialService.resolve(ACTOR, failed.getSource()))
                .thenReturn(Optional.of(new GitCredentialMaterial(
                        GitCredentialType.HTTPS, "alice", "token", null)));
        when(cloneExecutor.clone(any(), any(), any())).thenReturn(GitCloneResult.succeeded());

        GitSourcePreparationService service = service();
        GitSourcePreparationResult result = service.prepare(ACTOR, project(), workspace);

        assertThat(result.allReady()).isTrue();
        assertThat(ready.getStatus()).isEqualTo(ProjectRepositoryPreparationStatus.READY);
        assertThat(failed.getStatus()).isEqualTo(ProjectRepositoryPreparationStatus.READY);
        verify(cloneExecutor).clone(workspace.resolve("git"), failed,
                new GitCredentialMaterial(GitCredentialType.HTTPS, "alice", "token", null));
        verify(cloneExecutor, never()).clone(workspace.resolve("git"), ready, null);
    }

    @Test
    void persistsPartialFailureWithoutExposingCredentialsOrRollingBackSuccess() throws Exception {
        ProjectRepositoryConfiguration first = configuration("frontend");
        ProjectRepositoryConfiguration second = configuration("backend");
        when(repository.findByPlatformIdAndProjectIdOrderBySortOrderAscIdAsc(
                "platform-1", PROJECT_ID)).thenReturn(List.of(first, second));
        when(credentialService.resolve(ACTOR, first.getSource()))
                .thenReturn(Optional.empty());
        when(credentialService.resolve(ACTOR, second.getSource()))
                .thenReturn(Optional.empty());
        when(cloneExecutor.clone(workspace.resolve("git"), first, null))
                .thenReturn(GitCloneResult.failure("GIT_CREDENTIAL_REQUIRED", "需要配置 Git 凭据"));
        when(cloneExecutor.clone(workspace.resolve("git"), second, null))
                .thenReturn(GitCloneResult.succeeded());

        GitSourcePreparationResult result = service().prepare(ACTOR, project(), workspace);

        assertThat(result.allReady()).isFalse();
        assertThat(first.getStatus()).isEqualTo(ProjectRepositoryPreparationStatus.FAILED);
        assertThat(first.getErrorCode()).isEqualTo("GIT_CREDENTIAL_REQUIRED");
        assertThat(first.getErrorMessage()).doesNotContain("token");
        assertThat(second.getStatus()).isEqualTo(ProjectRepositoryPreparationStatus.READY);
        verify(repository, org.mockito.Mockito.times(4)).saveAndFlush(any());
        assertThat(Files.isDirectory(workspace.resolve("git"))).isTrue();
    }

    private GitSourcePreparationService service() {
        return new GitSourcePreparationService(repository, credentialService, cloneExecutor);
    }

    private ProjectRepositoryConfiguration configuration(String directory) {
        return new ProjectRepositoryConfiguration(
                "platform-1", PROJECT_ID, "https://git.example.com/" + directory + ".git",
                null, "main", directory, 0);
    }

    private ProjectConfiguration project() {
        ProjectConfiguration project = org.mockito.Mockito.mock(ProjectConfiguration.class);
        when(project.getId()).thenReturn(PROJECT_ID);
        when(project.getPlatformId()).thenReturn("platform-1");
        return project;
    }

    private static final UUID PROJECT_ID = UUID.fromString("018f2a6e-6a26-7b6e-8c50-5b1b3e65c9f1");
}
