package com.nexumcraft.platform.workspace.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersion;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionFile;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionKind;
import com.nexumcraft.platform.workspace.domain.WorkspaceStatus;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionFileRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionRepository;
import com.nexumcraft.platform.workspace.web.WorkspaceRecoveryResponse;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

/** 验证缺失工作区从 checkpoint 原子恢复及失败可重试。 */
class WorkspaceRecoveryServiceTest {
    private static final String PLATFORM_ID = "platform-a";

    @TempDir
    private Path platformRoot;

    private WorkspaceAccessPolicy accessPolicy;
    private WorkspaceRepository workspaceRepository;
    private WorkspaceVersionRepository versionRepository;
    private WorkspaceVersionFileRepository fileRepository;
    private WorkspaceBlobStore blobStore;
    private WorkspaceRecoveryService service;
    private WorkspaceConfiguration workspace;
    private UUID workspaceId;
    private AuthenticatedUser actor;
    private String oneHash;
    private String twoHash;

    @BeforeEach
    void setUp() throws Exception {
        PlatformProperties properties = new PlatformProperties();
        properties.setPlatformId(PLATFORM_ID);
        properties.setRootDirectory(platformRoot.toString());
        accessPolicy = Mockito.mock(WorkspaceAccessPolicy.class);
        workspaceRepository = Mockito.mock(WorkspaceRepository.class);
        versionRepository = Mockito.mock(WorkspaceVersionRepository.class);
        fileRepository = Mockito.mock(WorkspaceVersionFileRepository.class);
        blobStore = Mockito.mock(WorkspaceBlobStore.class);
        Path workspacePath = platformRoot.resolve("project").resolve("workspace");
        workspace = new WorkspaceConfiguration(PLATFORM_ID, UUID.randomUUID(), "恢复测试",
                ProjectType.BLANK, "无 Git 分支", workspacePath.toString(), List.of());
        workspaceId = workspace.getId();
        actor = new AuthenticatedUser(UUID.randomUUID(), PLATFORM_ID, "alice", Set.of(), Set.of());
        when(accessPolicy.requireActiveWorkspace(actor, workspaceId)).thenReturn(workspace);
        oneHash = hash("one\n");
        twoHash = hash("two\n");
        when(accessPolicy.requireActiveWorkspace(workspaceId)).thenReturn(workspace);
        when(workspaceRepository.findByPlatformIdAndIdForUpdate(PLATFORM_ID, workspaceId))
                .thenReturn(Optional.of(workspace));
        WorkspaceVersion references = version("references");
        WorkspaceVersion artifacts = version("artifacts");
        UUID referencesId = references.getId();
        UUID artifactsId = artifacts.getId();
        when(versionRepository
                .findByPlatformIdAndWorkspaceIdAndScopeDirAndKindOrderByCreatedAtDesc(
                        eq(PLATFORM_ID), eq(workspaceId), eq("references"),
                        eq(WorkspaceVersionKind.CHECKPOINT))).thenReturn(List.of(references));
        when(versionRepository
                .findByPlatformIdAndWorkspaceIdAndScopeDirAndKindOrderByCreatedAtDesc(
                        eq(PLATFORM_ID), eq(workspaceId), eq("artifacts"),
                        eq(WorkspaceVersionKind.CHECKPOINT))).thenReturn(List.of(artifacts));
        when(fileRepository.findByVersionIdOrderByPath(referencesId)).thenReturn(List.of(
                WorkspaceVersionFile.create(referencesId, "one.txt", oneHash, 4)));
        when(fileRepository.findByVersionIdOrderByPath(artifactsId)).thenReturn(List.of(
                WorkspaceVersionFile.create(artifactsId, "two.txt", twoHash, 4)));
        when(blobStore.open(PLATFORM_ID, oneHash)).thenReturn(download("one\n"));
        when(blobStore.open(PLATFORM_ID, twoHash)).thenReturn(download("two\n"));
        service = new WorkspaceRecoveryService(properties, accessPolicy, workspaceRepository,
                versionRepository, fileRepository, blobStore);
    }

    @Test
    void shouldRecoverMissingWorkspaceFromLatestCheckpointsAtomically() throws Exception {
        WorkspaceRecoveryResponse response = service.recover(actor, workspaceId);

        Path root = Path.of(workspace.getPath());
        assertThat(response.status()).isEqualTo("recovered");
        assertThat(response.restoredScopeCount()).isEqualTo(2);
        assertThat(response.restoredFileCount()).isEqualTo(2);
        assertThat(response.restoredBytes()).isEqualTo(8);
        assertThat(workspace.getStatus()).isEqualTo(WorkspaceStatus.READY);
        assertThat(Files.readString(root.resolve("references/one.txt"))).isEqualTo("one\n");
        assertThat(Files.readString(root.resolve("artifacts/two.txt"))).isEqualTo("two\n");
    }

    @Test
    void shouldKeepEmptyWorkspaceAndRecoveringStatusWhenStorageFails() throws Exception {
        Path root = Files.createDirectories(Path.of(workspace.getPath()));
        when(blobStore.open(PLATFORM_ID, oneHash)).thenThrow(new WorkspaceBlobStorageException());

        assertThatThrownBy(() -> service.recover(actor, workspaceId))
                .isInstanceOf(WorkspaceRecoveryFailedException.class)
                .extracting(exception -> ((WorkspaceException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.WORKSPACE_RECOVERY_FAILED);

        try (var entries = Files.list(root)) {
            assertThat(entries).isEmpty();
        }
        assertThat(workspace.getStatus()).isEqualTo(WorkspaceStatus.RECOVERING);
    }

    @Test
    void shouldNotInstallFirstScopeWhenLaterScopeBlobFails() throws Exception {
        Path root = Files.createDirectories(Path.of(workspace.getPath()));
        when(blobStore.open(PLATFORM_ID, twoHash)).thenThrow(new WorkspaceBlobStorageException());

        assertThatThrownBy(() -> service.recover(actor, workspaceId))
                .isInstanceOf(WorkspaceRecoveryFailedException.class);

        assertThat(Files.exists(root.resolve("references/one.txt"))).isFalse();
        try (var entries = Files.list(root)) {
            assertThat(entries).isEmpty();
        }
    }

    @Test
    void shouldBeIdempotentWhenWorkspaceAlreadyHasContent() throws Exception {
        Path root = Files.createDirectories(Path.of(workspace.getPath()));
        Files.writeString(root.resolve("keep.txt"), "keep");

        WorkspaceRecoveryResponse response = service.recover(actor, workspaceId);

        assertThat(response.status()).isEqualTo("not_required");
        assertThat(response.restoredFileCount()).isZero();
        verify(blobStore, never()).open(any(), any());
        assertThat(Files.readString(root.resolve("keep.txt"))).isEqualTo("keep");
    }

    @Test
    void shouldHideWorkspaceOutsideCurrentPlatform() {
        UUID foreignId = UUID.randomUUID();
        when(accessPolicy.requireActiveWorkspace(foreignId))
                .thenThrow(new WorkspaceException(ApiErrorCode.NOT_FOUND));
        when(accessPolicy.requireActiveWorkspace(actor, foreignId))
                .thenThrow(new WorkspaceException(ApiErrorCode.NOT_FOUND));

        assertThatThrownBy(() -> service.recover(actor, foreignId))
                .isInstanceOf(WorkspaceException.class)
                .extracting(exception -> ((WorkspaceException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.NOT_FOUND);
        verify(workspaceRepository, never()).findByPlatformIdAndIdForUpdate(any(), eq(foreignId));
    }

    private WorkspaceVersion version(String scopeDir) {
        WorkspaceVersion version = Mockito.mock(WorkspaceVersion.class);
        when(version.getId()).thenReturn(UUID.randomUUID());
        when(version.getScopeDir()).thenReturn(scopeDir);
        when(version.getKind()).thenReturn(WorkspaceVersionKind.CHECKPOINT);
        return version;
    }

    private WorkspaceBlobDownload download(String value) {
        byte[] content = value.getBytes(StandardCharsets.UTF_8);
        return new WorkspaceBlobDownload(new ByteArrayInputStream(content), content.length,
                "text/plain", () -> { });
    }

    private String hash(String value) throws Exception {
        return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8)));
    }
}
