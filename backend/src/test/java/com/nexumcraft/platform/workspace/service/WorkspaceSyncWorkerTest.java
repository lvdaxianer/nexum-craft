package com.nexumcraft.platform.workspace.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncEntry;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncOperation;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncStatus;
import com.nexumcraft.platform.workspace.repository.WorkspaceBlobObjectRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceSyncEntryRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;
import org.springframework.data.domain.Pageable;

/**
 * 验证同步 worker 的上传、失败保留、过期 claim 和删除传播。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
class WorkspaceSyncWorkerTest {
    private static final String PLATFORM_ID = "platform-a";
    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final String HASH = "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824";

    @TempDir
    Path workspaceRoot;

    private WorkspaceSyncEntryRepository entryRepository;
    private WorkspaceRepository workspaceRepository;
    private WorkspaceBlobStore blobStore;
    private WorkspaceBlobObjectRepository blobRepository;
    private WorkspaceCheckpointService checkpointService;
    private WorkspaceVersionProperties properties;
    private WorkspaceSyncWorker worker;
    private WorkspaceConfiguration workspace;

    @BeforeEach
    void setUp() {
        entryRepository = Mockito.mock(WorkspaceSyncEntryRepository.class);
        workspaceRepository = Mockito.mock(WorkspaceRepository.class);
        blobStore = Mockito.mock(WorkspaceBlobStore.class);
        blobRepository = Mockito.mock(WorkspaceBlobObjectRepository.class);
        checkpointService = Mockito.mock(WorkspaceCheckpointService.class);
        properties = new WorkspaceVersionProperties();
        worker = new WorkspaceSyncWorker(entryRepository, workspaceRepository, blobStore,
                blobRepository, checkpointService, properties);
        workspace = Mockito.mock(WorkspaceConfiguration.class);
        when(workspace.getId()).thenReturn(WORKSPACE_ID);
        when(workspace.getPath()).thenReturn(workspaceRoot.toString());
        when(workspaceRepository.findByPlatformIdAndId(PLATFORM_ID, WORKSPACE_ID))
                .thenReturn(Optional.of(workspace));
        when(entryRepository.findByPlatformIdAndWorkspaceIdAndStatusAndUpdatedAtBeforeOrderByCreatedAtAsc(
                eq(PLATFORM_ID), eq(WORKSPACE_ID), eq(WorkspaceSyncStatus.UPLOADING),
                any(Instant.class), any(Pageable.class))).thenReturn(List.of());
        when(entryRepository.findByPlatformIdAndWorkspaceIdAndStatusOrderByCreatedAtAsc(
                eq(PLATFORM_ID), eq(WORKSPACE_ID), eq(WorkspaceSyncStatus.PENDING), any(Pageable.class)))
                .thenReturn(List.of());
        when(entryRepository.existsByPlatformIdAndWorkspaceIdAndScopeDirAndStatusIn(
                any(), any(), any(), any())).thenReturn(false);
        when(blobRepository.findById(any())).thenReturn(Optional.empty());
    }

    /** 上传成功后应标记 done 并生成 checkpoint。 */
    @Test
    void shouldUploadAndCheckpointAfterPendingEntry() throws Exception {
        Path file = Files.createDirectories(workspaceRoot.resolve("references"))
                .resolve("需求.md");
        Files.writeString(file, "hello");
        WorkspaceSyncEntry entry = WorkspaceSyncEntry.create(
                PLATFORM_ID, WORKSPACE_ID, "references", WorkspaceSyncOperation.UPSERT,
                "需求.md", HASH);
        when(entryRepository.findByPlatformIdAndWorkspaceIdAndStatusOrderByCreatedAtAsc(
                eq(PLATFORM_ID), eq(WORKSPACE_ID), eq(WorkspaceSyncStatus.PENDING), any(Pageable.class)))
                .thenReturn(List.of(entry));
        when(blobStore.store(eq(PLATFORM_ID), eq(HASH), any(), eq(5L), any()))
                .thenReturn(new StoredWorkspaceBlob("key", 5L, "text/markdown", HASH));

        int completed = worker.processBatch(PLATFORM_ID, WORKSPACE_ID);

        assertThat(completed).isEqualTo(1);
        assertThat(entry.getStatus()).isEqualTo(WorkspaceSyncStatus.DONE);
        verify(blobStore).store(eq(PLATFORM_ID), eq(HASH), any(), eq(5L), any());
        verify(checkpointService).checkpoint(
                PLATFORM_ID, WORKSPACE_ID, "references", workspaceRoot.resolve("references"));
    }

    /** 存储失败时应保留 failed 状态与重试次数，不能误生成 checkpoint。 */
    @Test
    void shouldKeepFailedStateWhenBlobStoreFails() throws Exception {
        Path file = Files.createDirectories(workspaceRoot.resolve("references"))
                .resolve("需求.md");
        Files.writeString(file, "hello");
        WorkspaceSyncEntry entry = WorkspaceSyncEntry.create(
                PLATFORM_ID, WORKSPACE_ID, "references", WorkspaceSyncOperation.UPSERT,
                "需求.md", HASH);
        when(entryRepository.findByPlatformIdAndWorkspaceIdAndStatusOrderByCreatedAtAsc(
                eq(PLATFORM_ID), eq(WORKSPACE_ID), eq(WorkspaceSyncStatus.PENDING), any(Pageable.class)))
                .thenReturn(List.of(entry));
        when(blobStore.store(eq(PLATFORM_ID), eq(HASH), any(), eq(5L), any()))
                .thenThrow(new WorkspaceBlobStorageException());

        assertThat(worker.processBatch(PLATFORM_ID, WORKSPACE_ID)).isZero();

        assertThat(entry.getStatus()).isEqualTo(WorkspaceSyncStatus.FAILED);
        assertThat(entry.getRetryCount()).isEqualTo(1);
        verify(checkpointService, never()).checkpoint(any(), any(), any(), any());
    }

    /** 过期 uploading claim 应允许重新领取并完成。 */
    @Test
    void shouldReclaimExpiredUploadingEntry() throws Exception {
        Path file = Files.createDirectories(workspaceRoot.resolve("references"))
                .resolve("需求.md");
        Files.writeString(file, "hello");
        WorkspaceSyncEntry entry = WorkspaceSyncEntry.create(
                PLATFORM_ID, WORKSPACE_ID, "references", WorkspaceSyncOperation.UPSERT,
                "需求.md", HASH);
        entry.markUploading();
        when(entryRepository.findByPlatformIdAndWorkspaceIdAndStatusAndUpdatedAtBeforeOrderByCreatedAtAsc(
                eq(PLATFORM_ID), eq(WORKSPACE_ID), eq(WorkspaceSyncStatus.UPLOADING),
                any(Instant.class), any(Pageable.class))).thenReturn(List.of(entry));
        when(blobStore.store(eq(PLATFORM_ID), eq(HASH), any(), eq(5L), any()))
                .thenReturn(new StoredWorkspaceBlob("key", 5L, "text/markdown", HASH));

        assertThat(worker.processBatch(PLATFORM_ID, WORKSPACE_ID)).isEqualTo(1);
        assertThat(entry.getStatus()).isEqualTo(WorkspaceSyncStatus.DONE);
    }

    /** 删除事件不上传内容，但应照常完成并生成不含该路径的 checkpoint。 */
    @Test
    void shouldPropagateDeleteWithoutUploading() {
        WorkspaceSyncEntry entry = WorkspaceSyncEntry.create(
                PLATFORM_ID, WORKSPACE_ID, "artifacts", WorkspaceSyncOperation.DELETE,
                "build.zip", null);
        when(entryRepository.findByPlatformIdAndWorkspaceIdAndStatusOrderByCreatedAtAsc(
                eq(PLATFORM_ID), eq(WORKSPACE_ID), eq(WorkspaceSyncStatus.PENDING), any(Pageable.class)))
                .thenReturn(List.of(entry));

        assertThat(worker.processBatch(PLATFORM_ID, WORKSPACE_ID)).isEqualTo(1);

        assertThat(entry.getStatus()).isEqualTo(WorkspaceSyncStatus.DONE);
        verify(blobStore, never()).store(any(), any(), any(), any(Long.class), any());
        verify(checkpointService).checkpoint(
                PLATFORM_ID, WORKSPACE_ID, "artifacts", workspaceRoot.resolve("artifacts"));
    }
}
