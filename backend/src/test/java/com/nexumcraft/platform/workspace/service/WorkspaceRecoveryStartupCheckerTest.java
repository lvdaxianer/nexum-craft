package com.nexumcraft.platform.workspace.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceStatus;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionKind;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

/** 验证应用启动时能识别需要灾备恢复的工作区。 */
class WorkspaceRecoveryStartupCheckerTest {
    private static final String PLATFORM_ID = "platform-a";

    @TempDir
    private Path platformRoot;

    private WorkspaceRepository workspaceRepository;
    private WorkspaceVersionRepository versionRepository;
    private WorkspaceVersionProperties versionProperties;
    private WorkspaceRecoveryStartupChecker checker;

    @BeforeEach
    void setUp() {
        PlatformProperties platformProperties = new PlatformProperties();
        platformProperties.setPlatformId(PLATFORM_ID);
        platformProperties.setRootDirectory(platformRoot.toString());
        workspaceRepository = Mockito.mock(WorkspaceRepository.class);
        versionRepository = Mockito.mock(WorkspaceVersionRepository.class);
        versionProperties = new WorkspaceVersionProperties();
        checker = new WorkspaceRecoveryStartupChecker(platformProperties, workspaceRepository,
                versionRepository, versionProperties);
    }

    @Test
    void shouldMarkMissingWorkspaceAsRecoveringWhenCheckpointExists() {
        WorkspaceConfiguration workspace = workspace("missing");
        when(workspaceRepository.findByPlatformIdOrderByIdDesc(PLATFORM_ID))
                .thenReturn(List.of(workspace));
        when(versionRepository
                .findByPlatformIdAndWorkspaceIdAndScopeDirAndKindOrderByCreatedAtDesc(
                        PLATFORM_ID, workspace.getId(), "references", WorkspaceVersionKind.CHECKPOINT))
                .thenReturn(List.of(Mockito.mock(com.nexumcraft.platform.workspace.domain.WorkspaceVersion.class)));
        when(versionRepository
                .findByPlatformIdAndWorkspaceIdAndScopeDirAndKindOrderByCreatedAtDesc(
                        PLATFORM_ID, workspace.getId(), "artifacts", WorkspaceVersionKind.CHECKPOINT))
                .thenReturn(List.of());

        checker.check();

        assertThat(workspace.getStatus()).isEqualTo(WorkspaceStatus.RECOVERING);
        verify(workspaceRepository).saveAndFlush(workspace);
    }

    @Test
    void shouldMarkEmptyWorkspaceAsRecoveringWhenCheckpointExists() throws Exception {
        WorkspaceConfiguration workspace = workspace("empty");
        Files.createDirectories(Path.of(workspace.getPath()).resolve("references"));
        when(workspaceRepository.findByPlatformIdOrderByIdDesc(PLATFORM_ID))
                .thenReturn(List.of(workspace));
        when(versionRepository
                .findByPlatformIdAndWorkspaceIdAndScopeDirAndKindOrderByCreatedAtDesc(
                        PLATFORM_ID, workspace.getId(), "references", WorkspaceVersionKind.CHECKPOINT))
                .thenReturn(List.of(Mockito.mock(com.nexumcraft.platform.workspace.domain.WorkspaceVersion.class)));
        when(versionRepository
                .findByPlatformIdAndWorkspaceIdAndScopeDirAndKindOrderByCreatedAtDesc(
                        PLATFORM_ID, workspace.getId(), "artifacts", WorkspaceVersionKind.CHECKPOINT))
                .thenReturn(List.of());

        checker.check();

        assertThat(workspace.getStatus()).isEqualTo(WorkspaceStatus.RECOVERING);
    }

    @Test
    void shouldLeaveWorkspaceUnchangedWithoutCheckpointOrWithContent() throws Exception {
        WorkspaceConfiguration withoutCheckpoint = workspace("no-checkpoint");
        WorkspaceConfiguration withContent = workspace("with-content");
        Path contentRoot = Files.createDirectories(Path.of(withContent.getPath()));
        Files.writeString(contentRoot.resolve("keep.txt"), "keep");
        when(workspaceRepository.findByPlatformIdOrderByIdDesc(PLATFORM_ID))
                .thenReturn(List.of(withoutCheckpoint, withContent));
        when(versionRepository
                .findByPlatformIdAndWorkspaceIdAndScopeDirAndKindOrderByCreatedAtDesc(
                        any(), any(), any(), any())).thenReturn(List.of());

        checker.check();

        assertThat(withoutCheckpoint.getStatus()).isEqualTo(WorkspaceStatus.READY);
        assertThat(withContent.getStatus()).isEqualTo(WorkspaceStatus.READY);
        verify(workspaceRepository, never()).saveAndFlush(any());
    }

    @Test
    void shouldSkipCheckWhenDisabled() {
        versionProperties.setStartupRecoveryCheckEnabled(false);
        WorkspaceConfiguration workspace = workspace("disabled");
        when(workspaceRepository.findByPlatformIdOrderByIdDesc(PLATFORM_ID))
                .thenReturn(List.of(workspace));

        checker.check();

        verify(workspaceRepository, never()).findByPlatformIdOrderByIdDesc(PLATFORM_ID);
    }

    private WorkspaceConfiguration workspace(String name) {
        Path path = platformRoot.resolve(name);
        return new WorkspaceConfiguration(PLATFORM_ID, UUID.randomUUID(), name,
                ProjectType.BLANK, "无 Git 分支", path.toString(), List.of());
    }
}
