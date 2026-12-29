package com.nexumcraft.platform.session.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.model.domain.ModelConfiguration;
import com.nexumcraft.platform.model.domain.ModelType;
import com.nexumcraft.platform.model.repository.ModelConfigurationRepository;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.domain.ProjectScenario;
import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.project.service.ProjectException;
import com.nexumcraft.platform.project.service.ProjectRepositoryConfigurationService;
import com.nexumcraft.platform.project.service.ProjectTemplateSessionProvisioner;
import com.nexumcraft.platform.session.domain.SessionBinding;
import com.nexumcraft.platform.session.repository.SessionBindingRepository;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.service.WorkspaceAccessPolicy;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SessionBindingRecoveryTest {
    private final AuthenticatedUser actor = new AuthenticatedUser(
            TestIds.id(7L), "platform-1", "operator", Set.of(), Set.of());
    private final UUID workspaceId = TestIds.id(9L);
    private final UUID projectId = TestIds.id(10L);
    private final UUID textModelId = TestIds.id(11L);
    private final UUID multimodalModelId = TestIds.id(12L);
    private final SessionBindingRepository bindingRepository = mock(SessionBindingRepository.class);
    private final WorkspaceAccessPolicy accessPolicy = mock(WorkspaceAccessPolicy.class);
    private final ProjectTemplateSessionProvisioner provisioner = mock(ProjectTemplateSessionProvisioner.class);
    private final NexumSessionGateway sessionGateway = mock(NexumSessionGateway.class);
    private final ProjectRepository projectRepository = mock(ProjectRepository.class);
    private final WorkspaceRepository workspaceRepository = mock(WorkspaceRepository.class);
    private final ModelConfigurationRepository modelRepository = mock(ModelConfigurationRepository.class);
    private final ProjectRepositoryConfigurationService repositoryConfigurationService =
            mock(ProjectRepositoryConfigurationService.class);
    private final SessionBindingService service = new SessionBindingService(
            properties(), projectRepository, workspaceRepository, modelRepository,
            bindingRepository, accessPolicy, provisioner, repositoryConfigurationService, sessionGateway);
    private final WorkspaceConfiguration workspace = mock(WorkspaceConfiguration.class);
    private final ProjectConfiguration project = mock(ProjectConfiguration.class);
    private final ModelConfiguration textModel = model(textModelId, ModelType.TEXT_GENERATION);
    private final ModelConfiguration multimodalModel = model(multimodalModelId, ModelType.MULTIMODAL);
    private final ProjectTemplateSessionProvisioner.PreparedCapabilities capabilities =
            new ProjectTemplateSessionProvisioner.PreparedCapabilities("template prompt", List.of());
    private SessionBinding original;

    @BeforeEach
    void setUp() {
        original = new SessionBinding(
                actor.platformId(), projectId, workspaceId, ProjectScenario.DELIVERY,
                "missing-session", textModelId, multimodalModelId, "{}", 31L);
        when(bindingRepository.findByPlatformIdAndWorkspaceId(actor.platformId(), workspaceId))
                .thenReturn(Optional.of(original));
        when(workspace.getProjectId()).thenReturn(projectId);
        when(workspace.getId()).thenReturn(workspaceId);
        when(workspace.getName()).thenReturn("workspace");
        when(workspace.getType()).thenReturn(ProjectType.FOLDER);
        when(workspace.getBranch()).thenReturn("main");
        when(project.getId()).thenReturn(projectId);
        when(project.getScenario()).thenReturn(ProjectScenario.DELIVERY);
        when(project.getTextModelId()).thenReturn(textModelId);
        when(project.getMultimodalModelId()).thenReturn(multimodalModelId);
    }

    @Test
    void recreatesMissingRuntimeSessionAndConditionallyRebindsWorkspace() {
        arrangeContext();
        NexumSessionResult replacement = new NexumSessionResult("replacement-session", 0L);
        SessionBinding rebound = new SessionBinding(
                actor.platformId(), projectId, workspaceId, ProjectScenario.DELIVERY,
                replacement.sessionId(), textModelId, multimodalModelId, "{}", 0L);
        when(provisioner.ensureSession(any(), eq(Optional.of(new NexumSessionResult("missing-session", 31L))),
                eq(capabilities))).thenThrow(new NexumSessionMissingException());
        when(provisioner.ensureSession(any(), eq(Optional.empty()), eq(capabilities))).thenReturn(replacement);
        when(bindingRepository.replaceRuntimeSessionIfCurrent(
                actor.platformId(), workspaceId, "missing-session", "replacement-session"))
                .thenReturn(1);
        when(bindingRepository.findByPlatformIdAndWorkspaceId(actor.platformId(), workspaceId))
                .thenReturn(Optional.of(original), Optional.of(rebound));

        SessionBinding result = service.getOrCreate(actor, workspaceId);

        assertThat(result.getSessionId()).isEqualTo("replacement-session");
        assertThat(result.getLastEventSequence()).isZero();
        verify(bindingRepository).replaceRuntimeSessionIfCurrent(
                actor.platformId(), workspaceId, "missing-session", "replacement-session");
    }

    @Test
    void returnsExistingBindingWhenAnotherRequestWinsRecovery() {
        arrangeContext();
        NexumSessionResult replacement = new NexumSessionResult("orphan-session", 0L);
        SessionBinding winner = new SessionBinding(
                actor.platformId(), projectId, workspaceId, ProjectScenario.DELIVERY,
                "winner-session", textModelId, multimodalModelId, "{}", 0L);
        when(provisioner.ensureSession(any(), eq(Optional.of(new NexumSessionResult("missing-session", 31L))),
                eq(capabilities))).thenThrow(new NexumSessionMissingException());
        when(provisioner.ensureSession(any(), eq(Optional.empty()), eq(capabilities))).thenReturn(replacement);
        when(bindingRepository.replaceRuntimeSessionIfCurrent(
                actor.platformId(), workspaceId, "missing-session", "orphan-session"))
                .thenReturn(0);
        when(bindingRepository.findByPlatformIdAndWorkspaceId(actor.platformId(), workspaceId))
                .thenReturn(Optional.of(original), Optional.of(winner));

        SessionBinding result = service.getOrCreate(actor, workspaceId);

        assertThat(result.getSessionId()).isEqualTo("winner-session");
        verify(sessionGateway).delete("orphan-session");
    }

    @Test
    void doesNotRecreateForOtherRuntimeFailure() {
        arrangeContext();
        ProjectException failure = new ProjectException(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE);
        when(provisioner.ensureSession(any(), eq(Optional.of(new NexumSessionResult("missing-session", 31L))),
                eq(capabilities))).thenThrow(failure);

        assertThatThrownBy(() -> service.getOrCreate(actor, workspaceId)).isSameAs(failure);
        verify(bindingRepository, org.mockito.Mockito.never())
                .replaceRuntimeSessionIfCurrent(any(), any(), any(), any());
        verify(sessionGateway, org.mockito.Mockito.never()).delete(any());
    }

    @Test
    void cleansReplacementAndReturnsRetryableErrorWhenBindingUpdateFails() {
        arrangeContext();
        NexumSessionResult replacement = new NexumSessionResult("failed-bind-session", 0L);
        when(provisioner.ensureSession(any(), eq(Optional.of(new NexumSessionResult("missing-session", 31L))),
                eq(capabilities))).thenThrow(new NexumSessionMissingException());
        when(provisioner.ensureSession(any(), eq(Optional.empty()), eq(capabilities))).thenReturn(replacement);
        when(bindingRepository.replaceRuntimeSessionIfCurrent(
                actor.platformId(), workspaceId, "missing-session", "failed-bind-session"))
                .thenThrow(new IllegalStateException("database unavailable"));

        assertThatThrownBy(() -> service.getOrCreate(actor, workspaceId))
                .isInstanceOf(ProjectException.class)
                .satisfies(error -> assertThat(((ProjectException) error).getErrorCode())
                        .isEqualTo(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE));
        verify(sessionGateway).delete("failed-bind-session");
    }

    private void arrangeContext() {
        when(projectRepository.findByPlatformIdAndIdAndDeletedFalse(actor.platformId(), projectId))
                .thenReturn(Optional.of(project));
        when(workspaceRepository.findByPlatformIdAndId(actor.platformId(), workspaceId))
                .thenReturn(Optional.of(workspace));
        when(modelRepository.findByPlatformIdAndId(actor.platformId(), textModelId))
                .thenReturn(Optional.of(textModel));
        when(modelRepository.findByPlatformIdAndId(actor.platformId(), multimodalModelId))
                .thenReturn(Optional.of(multimodalModel));
        when(repositoryConfigurationService.responses(project, "main"))
                .thenReturn(List.of());
        when(provisioner.prepare(eq(projectId), any(Path.class))).thenReturn(capabilities);
    }

    private PlatformProperties properties() {
        PlatformProperties properties = mock(PlatformProperties.class);
        when(properties.getRootDirectory()).thenReturn(System.getProperty("java.io.tmpdir"));
        return properties;
    }

    private ModelConfiguration model(UUID id, ModelType type) {
        ModelConfiguration model = mock(ModelConfiguration.class);
        when(model.getId()).thenReturn(id);
        when(model.isEnabled()).thenReturn(true);
        when(model.getType()).thenReturn(type);
        when(model.getModel()).thenReturn(type.name().toLowerCase());
        return model;
    }

}
