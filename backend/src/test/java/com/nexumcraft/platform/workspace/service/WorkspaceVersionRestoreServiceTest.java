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
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncEntry;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersion;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionFile;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionKind;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionFileRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionRepository;
import com.nexumcraft.platform.workspace.web.WorkspaceVersionRestoreRequest;
import com.nexumcraft.platform.workspace.web.WorkspaceVersionSummaryResponse;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

/** 验证版本恢复的 blob 校验、原子切换、outbox 触发和安全快照。 */
class WorkspaceVersionRestoreServiceTest {
    private static final String PLATFORM_ID = "platform-a";
    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID VERSION_ID = UUID.randomUUID();
    private static final String OLD_HASH = "cba06b5736faf67e54b07b561eae94395e774c517a7d910a54369e1263ccfbd4";
    private static final String NEW_HASH = "11507a0e2f5e69d5dfa40a62a1bd7b6ee57e6bcd85c67c9b8431b36fff21c437";

    @TempDir
    Path workspaceRoot;

    private WorkspaceAccessPolicy accessPolicy;
    private WorkspaceRepository workspaceRepository;
    private WorkspaceVersionRepository versionRepository;
    private WorkspaceVersionFileRepository fileRepository;
    private WorkspaceManifestBuilder manifestBuilder;
    private WorkspaceVersionLifecycleService lifecycleService;
    private WorkspaceSyncService syncService;
    private WorkspaceBlobStore blobStore;
    private WorkspaceVersionRestoreService service;
    private WorkspaceConfiguration workspace;
    private WorkspaceVersion target;
    private AuthenticatedUser actor;

    @BeforeEach
    void setUp() throws Exception {
        Files.createDirectories(workspaceRoot.resolve("references"));
        Files.writeString(workspaceRoot.resolve("references/old.txt"), "old");
        PlatformProperties platformProperties = new PlatformProperties();
        platformProperties.setPlatformId(PLATFORM_ID);
        platformProperties.setRootDirectory(workspaceRoot.getParent().toString());
        accessPolicy = Mockito.mock(WorkspaceAccessPolicy.class);
        workspaceRepository = Mockito.mock(WorkspaceRepository.class);
        versionRepository = Mockito.mock(WorkspaceVersionRepository.class);
        fileRepository = Mockito.mock(WorkspaceVersionFileRepository.class);
        manifestBuilder = Mockito.mock(WorkspaceManifestBuilder.class);
        lifecycleService = Mockito.mock(WorkspaceVersionLifecycleService.class);
        syncService = Mockito.mock(WorkspaceSyncService.class);
        blobStore = Mockito.mock(WorkspaceBlobStore.class);
        service = new WorkspaceVersionRestoreService(platformProperties, accessPolicy,
                workspaceRepository, versionRepository, fileRepository, manifestBuilder,
                lifecycleService, syncService, blobStore);
        workspace = Mockito.mock(WorkspaceConfiguration.class);
        when(workspace.getId()).thenReturn(WORKSPACE_ID);
        when(workspace.getPath()).thenReturn(workspaceRoot.toString());
        when(accessPolicy.requireActiveWorkspace(WORKSPACE_ID)).thenReturn(workspace);
        when(workspaceRepository.findByPlatformIdAndIdForUpdate(PLATFORM_ID, WORKSPACE_ID))
                .thenReturn(Optional.of(workspace));
        actor = new AuthenticatedUser(UUID.randomUUID(), PLATFORM_ID, "alice", Set.of(), Set.of());
        when(accessPolicy.requireActiveWorkspace(actor, WORKSPACE_ID)).thenReturn(workspace);
        target = Mockito.mock(WorkspaceVersion.class);
        when(target.getId()).thenReturn(VERSION_ID);
        when(target.getKind()).thenReturn(WorkspaceVersionKind.MANUAL);
        when(target.getScopeDir()).thenReturn("references");
        when(versionRepository.findByPlatformIdAndWorkspaceIdAndId(
                PLATFORM_ID, WORKSPACE_ID, VERSION_ID)).thenReturn(Optional.of(target));
        when(fileRepository.findByVersionIdOrderByPath(VERSION_ID)).thenReturn(List.of(
                WorkspaceVersionFile.create(VERSION_ID, "new.txt", NEW_HASH, 3L)));
        when(manifestBuilder.build(workspaceRoot.resolve("references"))).thenReturn(
                new WorkspaceManifestSnapshot(
                        List.of(new WorkspaceManifestFile("old.txt", OLD_HASH, 3L)),
                        "current-manifest", 3L));
        when(blobStore.open(PLATFORM_ID, NEW_HASH)).thenReturn(new WorkspaceBlobDownload(
                new ByteArrayInputStream("new".getBytes()), 3L, "text/plain", () -> {
                }));
        when(syncService.enqueueFileChange(eq(PLATFORM_ID), eq(WORKSPACE_ID),
                eq(workspaceRoot), any(), any())).thenReturn(Optional.of(Mockito.mock(WorkspaceSyncEntry.class)));
    }

    /** 恢复成功时先校验 blob，再切换目录并写入 upsert/delete outbox。 */
    @Test
    void shouldRestoreAtomicallyAndEnqueueChanges() throws Exception {
        var result = service.restore(actor, WORKSPACE_ID, VERSION_ID,
                new WorkspaceVersionRestoreRequest(false));

        assertThat(Files.readString(workspaceRoot.resolve("references/new.txt"))).isEqualTo("new");
        assertThat(Files.exists(workspaceRoot.resolve("references/old.txt"))).isFalse();
        assertThat(result.overwrittenFileCount()).isEqualTo(2);
        assertThat(result.queuedChangeCount()).isEqualTo(2);
        assertThat(result.checkpointScheduled()).isTrue();
        verify(syncService, org.mockito.Mockito.times(2)).enqueueFileChange(
                eq(PLATFORM_ID), eq(WORKSPACE_ID), eq(workspaceRoot), any(), any());
    }

    /** 目标版本中未变化的文件不应被计入覆盖影响摘要。 */
    @Test
    void shouldExcludeUnchangedFilesFromRestoreImpact() throws Exception {
        Files.writeString(workspaceRoot.resolve("references/same.txt"), "old");
        when(manifestBuilder.build(workspaceRoot.resolve("references"))).thenReturn(
                new WorkspaceManifestSnapshot(
                        List.of(
                                new WorkspaceManifestFile("old.txt", OLD_HASH, 3L),
                                new WorkspaceManifestFile("same.txt", OLD_HASH, 3L)),
                        "current-manifest", 6L));
        when(fileRepository.findByVersionIdOrderByPath(VERSION_ID)).thenReturn(List.of(
                WorkspaceVersionFile.create(VERSION_ID, "new.txt", NEW_HASH, 3L),
                WorkspaceVersionFile.create(VERSION_ID, "same.txt", OLD_HASH, 3L)));
        when(blobStore.open(PLATFORM_ID, OLD_HASH)).thenReturn(new WorkspaceBlobDownload(
                new ByteArrayInputStream("old".getBytes()), 3L, "text/plain", () -> {
                }));

        var result = service.restore(actor, WORKSPACE_ID, VERSION_ID,
                new WorkspaceVersionRestoreRequest(false));

        assertThat(result.overwrittenFileCount()).isEqualTo(2);
        assertThat(result.overwrittenBytes()).isEqualTo(3L);
    }

    /** blob 校验失败时原工作副本不变，也不创建同步条目。 */
    @Test
    void shouldPreserveLiveWorkspaceWhenBlobIsInvalid() throws Exception {
        when(blobStore.open(PLATFORM_ID, NEW_HASH)).thenReturn(new WorkspaceBlobDownload(
                new ByteArrayInputStream("bad".getBytes()), 3L, "text/plain", () -> {
                }));

        assertThatThrownBy(() -> service.restore(actor, WORKSPACE_ID, VERSION_ID,
                new WorkspaceVersionRestoreRequest(false)))
                .isInstanceOf(WorkspaceBlobStorageException.class);
        assertThat(Files.readString(workspaceRoot.resolve("references/old.txt"))).isEqualTo("old");
        assertThat(Files.exists(workspaceRoot.resolve("references/new.txt"))).isFalse();
        verify(syncService, never()).enqueueFileChange(any(), any(), any(), any(), any());
    }

    /** 存在未保存变化且启用安全快照时先创建 manual 版本。 */
    @Test
    void shouldCreateSafetyVersionBeforeRestore() {
        WorkspaceVersionSummaryResponse snapshot = new WorkspaceVersionSummaryResponse(
                UUID.randomUUID(), "references", "manual", 3, "恢复前自动保存", 1, 3,
                OLD_HASH, "alice", Instant.now());
        when(versionRepository.findByPlatformIdAndWorkspaceIdAndScopeDirAndKindInOrderByVersionNoDesc(
                eq(PLATFORM_ID), eq(WORKSPACE_ID), eq("references"), any()))
                .thenReturn(List.of(target));
        when(target.getManifestHash()).thenReturn("latest-manifest");
        when(lifecycleService.create(eq(actor), eq(WORKSPACE_ID), any())).thenReturn(snapshot);

        service.restore(actor, WORKSPACE_ID, VERSION_ID, new WorkspaceVersionRestoreRequest(true));

        verify(lifecycleService).create(eq(actor), eq(WORKSPACE_ID), any());
    }
}
