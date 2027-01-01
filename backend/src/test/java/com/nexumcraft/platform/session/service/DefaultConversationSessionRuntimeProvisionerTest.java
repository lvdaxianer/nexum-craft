package com.nexumcraft.platform.session.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.model.domain.ModelConfiguration;
import com.nexumcraft.platform.model.domain.ModelType;
import com.nexumcraft.platform.model.repository.ModelConfigurationRepository;
import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.session.domain.ConversationSessionWorkspace;
import com.nexumcraft.platform.session.web.ConversationSessionCreateRequest;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

class DefaultConversationSessionRuntimeProvisionerTest {
    private final AuthenticatedUser actor = new AuthenticatedUser(
            TestIds.id(7L), "platform-1", "operator", Set.of(), Set.of());
    private final NexumSessionGateway gateway = mock(NexumSessionGateway.class);
    private final ModelConfigurationRepository modelRepository = mock(ModelConfigurationRepository.class);

    @Test
    void provisionsAProjectlessSessionWithDefaultModelsAndPrompt(@TempDir Path root) {
        PlatformProperties properties = properties(root);
        ModelConfiguration text = model(TestIds.id(31L), ModelType.TEXT_GENERATION);
        ModelConfiguration multimodal = model(TestIds.id(32L), ModelType.MULTIMODAL);
        when(modelRepository.findFirstByPlatformIdAndTypeAndEnabledTrueOrderByIdAsc(
                "platform-1", ModelType.TEXT_GENERATION)).thenReturn(java.util.Optional.of(text));
        when(modelRepository.findFirstByPlatformIdAndTypeAndEnabledTrueOrderByIdAsc(
                "platform-1", ModelType.MULTIMODAL)).thenReturn(java.util.Optional.of(multimodal));
        when(gateway.getOrCreate(any())).thenReturn(new NexumSessionResult("runtime-1", 0L));
        ConversationSessionWorkspace workspace = workspace(TestIds.id(33L), "快速会话");

        DefaultConversationSessionRuntimeProvisioner provisioner = new DefaultConversationSessionRuntimeProvisioner(
                properties, modelRepository, gateway);
        ConversationSessionRuntimeProvisioner.ProvisionedSession result = provisioner.provision(
                actor, workspace, new ConversationSessionCreateRequest(
                        "快速会话", ProjectType.BLANK, "main", "请先说明计划"));

        assertThat(result.runtimeSessionId()).isEqualTo("runtime-1");
        ArgumentCaptor<NexumSessionRequest> request = ArgumentCaptor.forClass(NexumSessionRequest.class);
        verify(gateway).getOrCreate(request.capture());
        assertThat(request.getValue().projectId()).isNull();
        assertThat(request.getValue().textModelId()).isEqualTo(TestIds.id(31L));
        assertThat(request.getValue().multimodalModelId()).isEqualTo(TestIds.id(32L));
        assertThat(request.getValue().userPrompt()).isEqualTo("请先说明计划");
        assertThat(request.getValue().workspaceDirectory()).isAbsolute();
        assertThat(Files.isDirectory(request.getValue().workspaceDirectory())).isTrue();
    }

    @Test
    void synchronizesCurrentDefaultModelsForAnExistingSession(@TempDir Path root) {
        PlatformProperties properties = properties(root);
        ModelConfiguration text = model(TestIds.id(38L), ModelType.TEXT_GENERATION);
        ModelConfiguration multimodal = model(TestIds.id(39L), ModelType.MULTIMODAL);
        when(modelRepository.findFirstByPlatformIdAndTypeAndEnabledTrueOrderByIdAsc(
                "platform-1", ModelType.TEXT_GENERATION)).thenReturn(java.util.Optional.of(text));
        when(modelRepository.findFirstByPlatformIdAndTypeAndEnabledTrueOrderByIdAsc(
                "platform-1", ModelType.MULTIMODAL)).thenReturn(java.util.Optional.of(multimodal));
        ConversationSessionWorkspace workspace = workspace(TestIds.id(40L), "旧会话");
        when(workspace.getPath()).thenReturn(root.resolveSibling("legacy-session").toString());

        DefaultConversationSessionRuntimeProvisioner provisioner = new DefaultConversationSessionRuntimeProvisioner(
                properties, modelRepository, gateway);
        provisioner.syncCurrentModels(actor, workspace);

        ArgumentCaptor<NexumSessionRequest> request = ArgumentCaptor.forClass(NexumSessionRequest.class);
        verify(gateway).syncModels(request.capture());
        assertThat(request.getValue().textModelId()).isEqualTo(TestIds.id(38L));
        assertThat(request.getValue().multimodalModelId()).isEqualTo(TestIds.id(39L));
    }

    @Test
    void synchronizesTheModelsBoundToTheSession(@TempDir Path root) {
        PlatformProperties properties = properties(root);
        UUID textId = TestIds.id(41L);
        UUID multimodalId = TestIds.id(42L);
        ModelConfiguration text = model(textId, ModelType.TEXT_GENERATION);
        ModelConfiguration multimodal = model(multimodalId, ModelType.MULTIMODAL);
        when(modelRepository.findByPlatformIdAndId("platform-1", textId))
                .thenReturn(java.util.Optional.of(text));
        when(modelRepository.findByPlatformIdAndId("platform-1", multimodalId))
                .thenReturn(java.util.Optional.of(multimodal));
        ConversationSessionWorkspace workspace = workspace(TestIds.id(43L), "固定模型会话");

        DefaultConversationSessionRuntimeProvisioner provisioner = new DefaultConversationSessionRuntimeProvisioner(
                properties, modelRepository, gateway);
        ConversationSessionRuntimeProvisioner.ModelSelection selection =
                provisioner.syncCurrentModels(actor, workspace, textId, multimodalId);

        ArgumentCaptor<NexumSessionRequest> request = ArgumentCaptor.forClass(NexumSessionRequest.class);
        verify(gateway).syncModels(request.capture());
        assertThat(request.getValue().textModelId()).isEqualTo(textId);
        assertThat(request.getValue().multimodalModelId()).isEqualTo(multimodalId);
        assertThat(selection.textModelId()).isEqualTo(textId);
        assertThat(selection.multimodalModelId()).isEqualTo(multimodalId);
        verify(modelRepository, never()).findFirstByPlatformIdAndTypeAndEnabledTrueOrderByIdAsc(
                any(), any());
    }

    @Test
    void forksTheWorkspaceBeforeRequestingRuntimeHistoryCopy(@TempDir Path root) throws Exception {
        PlatformProperties properties = properties(root);
        Path source = root.resolve("source");
        Files.createDirectories(source.resolve("references"));
        Files.writeString(source.resolve("references/note.txt"), "history context");
        when(gateway.fork(eq("runtime-source"), any(Path.class), any(String.class)))
                .thenReturn(new NexumSessionResult("runtime-target", 0L));
        ConversationSessionWorkspace sourceWorkspace = workspace(TestIds.id(34L), "源会话");
        when(sourceWorkspace.getPath()).thenReturn(source.toString());
        ConversationSessionWorkspace targetWorkspace = workspace(TestIds.id(35L), "Fork 会话");
        when(targetWorkspace.getPath()).thenReturn(root.resolve("target").toString());

        DefaultConversationSessionRuntimeProvisioner provisioner = new DefaultConversationSessionRuntimeProvisioner(
                properties, modelRepository, gateway);
        ConversationSessionRuntimeProvisioner.ProvisionedSession result = provisioner.fork(
                actor, sourceWorkspace, targetWorkspace, "runtime-source");

        assertThat(result.runtimeSessionId()).isEqualTo("runtime-target");
        Path target = new com.nexumcraft.platform.workspace.service.WorkspacePathBoundary(root.toString())
                .sessionDirectory(TestIds.id(35L).toString());
        assertThat(Files.readString(target.resolve("references/note.txt")))
                .isEqualTo("history context");
        verify(gateway).fork("runtime-source", target, "Fork 会话");
    }

    @Test
    void cleanupRejectsWorkspaceOutsidePlatformRoot(@TempDir Path root) throws Exception {
        PlatformProperties properties = properties(root.resolve("platform-root"));
        Path outside = Files.createTempDirectory(root, "outside-session-");
        ConversationSessionWorkspace workspace = workspace(TestIds.id(36L), "越界会话");
        when(workspace.getPath()).thenReturn(outside.toString());

        DefaultConversationSessionRuntimeProvisioner provisioner = new DefaultConversationSessionRuntimeProvisioner(
                properties, modelRepository, gateway);

        assertThatThrownBy(() -> provisioner.cleanup(actor, workspace, "runtime-outside"))
                .isInstanceOf(ConversationSessionException.class)
                .extracting(error -> ((ConversationSessionException) error).getErrorCode())
                .isEqualTo(ApiErrorCode.PATH_OUT_OF_BOUND);

        verify(gateway, never()).delete("runtime-outside");
        assertThat(Files.exists(outside)).isTrue();
    }

    @Test
    void cleanupRemovesTheControlledWorkspace(@TempDir Path root) throws Exception {
        PlatformProperties properties = properties(root);
        UUID workspaceId = TestIds.id(37L);
        Path directory = new com.nexumcraft.platform.workspace.service.WorkspacePathBoundary(root.toString())
                .sessionDirectory(workspaceId.toString());
        Files.createDirectories(directory.resolve("references"));
        Files.writeString(directory.resolve("references/note.txt"), "cleanup me");
        ConversationSessionWorkspace workspace = workspace(workspaceId, "待删除会话");
        when(workspace.getPath()).thenReturn(directory.toString());

        DefaultConversationSessionRuntimeProvisioner provisioner = new DefaultConversationSessionRuntimeProvisioner(
                properties, modelRepository, gateway);

        provisioner.cleanup(actor, workspace, "runtime-cleanup");

        InOrder calls = inOrder(gateway);
        calls.verify(gateway).cancel("runtime-cleanup");
        calls.verify(gateway).delete("runtime-cleanup");
        assertThat(Files.exists(directory)).isFalse();
    }

    @Test
    void cleanupStopsBeforeDeletingWhenRuntimeExecutionIsStillActive(@TempDir Path root) throws Exception {
        PlatformProperties properties = properties(root);
        UUID workspaceId = TestIds.id(44L);
        Path directory = new com.nexumcraft.platform.workspace.service.WorkspacePathBoundary(root.toString())
                .sessionDirectory(workspaceId.toString());
        Files.createDirectories(directory);
        ConversationSessionWorkspace workspace = workspace(workspaceId, "运行中会话");
        when(workspace.getPath()).thenReturn(directory.toString());
        doThrow(new IllegalStateException("cancel failed")).when(gateway).cancel("runtime-active");

        DefaultConversationSessionRuntimeProvisioner provisioner = new DefaultConversationSessionRuntimeProvisioner(
                properties, modelRepository, gateway);

        assertThatThrownBy(() -> provisioner.cleanup(actor, workspace, "runtime-active"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("cancel failed");

        verify(gateway, never()).delete("runtime-active");
        assertThat(Files.exists(directory)).isFalse();
    }

    private PlatformProperties properties(Path root) {
        PlatformProperties properties = new PlatformProperties();
        properties.setRootDirectory(root.toString());
        return properties;
    }

    private ConversationSessionWorkspace workspace(UUID id, String name) {
        ConversationSessionWorkspace workspace = mock(ConversationSessionWorkspace.class);
        when(workspace.getId()).thenReturn(id);
        when(workspace.getName()).thenReturn(name);
        when(workspace.getType()).thenReturn(ProjectType.BLANK);
        when(workspace.getBranch()).thenReturn("main");
        when(workspace.getPath()).thenReturn("_pending/" + id);
        return workspace;
    }

    private ModelConfiguration model(UUID id, ModelType type) {
        ModelConfiguration model = mock(ModelConfiguration.class);
        when(model.getId()).thenReturn(id);
        when(model.getType()).thenReturn(type);
        when(model.isEnabled()).thenReturn(true);
        return model;
    }
}
