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
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncOperation;
import com.nexumcraft.platform.workspace.web.WorkspaceMaterialUploadResponse;
import com.nexumcraft.platform.workspace.web.WorkspaceMaterialUploadStatus;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;
import org.springframework.mock.web.MockMultipartFile;

/** 验证工作区原始资料的路径边界、冲突保护、原子落盘和同步失败恢复。 */
class WorkspaceMaterialServiceTest {
    private static final String PLATFORM_ID = "platform-a";
    private static final UUID WORKSPACE_ID = UUID.randomUUID();

    @TempDir
    Path platformRoot;

    private WorkspaceAccessPolicy accessPolicy;
    private WorkspaceSyncService syncService;
    private WorkspaceVersionProperties versionProperties;
    private WorkspaceMaterialService service;
    private Path workspaceRoot;

    @BeforeEach
    void setUp() throws Exception {
        workspaceRoot = Files.createDirectories(platformRoot.resolve("project").resolve("workspace"));
        PlatformProperties platformProperties = Mockito.mock(PlatformProperties.class);
        when(platformProperties.getPlatformId()).thenReturn(PLATFORM_ID);
        when(platformProperties.getRootDirectory()).thenReturn(platformRoot.toString());
        versionProperties = new WorkspaceVersionProperties();
        accessPolicy = Mockito.mock(WorkspaceAccessPolicy.class);
        syncService = Mockito.mock(WorkspaceSyncService.class);
        WorkspaceAuditService auditService = Mockito.mock(WorkspaceAuditService.class);
        WorkspaceConfiguration workspace = Mockito.mock(WorkspaceConfiguration.class);
        when(workspace.getPath()).thenReturn(workspaceRoot.toString());
        when(accessPolicy.requireActiveWorkspace(any(AuthenticatedUser.class), eq(WORKSPACE_ID)))
                .thenReturn(workspace);
        when(syncService.enqueueFileChange(any(), eq(WORKSPACE_ID), any(), any(),
                eq(WorkspaceSyncOperation.UPSERT))).thenReturn(Optional.of(Mockito.mock(WorkspaceSyncEntry.class)));
        service = new WorkspaceMaterialService(
                platformProperties, versionProperties, accessPolicy, syncService, auditService);
    }

    @Test
    void shouldListRawMaterialsInStableFilenameOrder() throws Exception {
        Path raw = Files.createDirectories(workspaceRoot.resolve("references/raw"));
        Files.writeString(raw.resolve("z-last.md"), "z");
        Files.writeString(raw.resolve("a-first.md"), "a");
        AuthenticatedUser actor = Mockito.mock(AuthenticatedUser.class);

        assertThat(service.list(actor, WORKSPACE_ID)).extracting(item -> item.filename())
                .containsExactly("a-first.md", "z-last.md");
    }

    @Test
    void shouldRejectRawMaterialListWhenBoundaryIsExceeded() throws Exception {
        versionProperties.setMaxRawMaterialFiles(2);
        Path raw = Files.createDirectories(workspaceRoot.resolve("references/raw"));
        Files.writeString(raw.resolve("one.md"), "1");
        Files.writeString(raw.resolve("two.md"), "2");
        Files.writeString(raw.resolve("three.md"), "3");
        AuthenticatedUser actor = Mockito.mock(AuthenticatedUser.class);

        assertThatThrownBy(() -> service.list(actor, WORKSPACE_ID))
                .isInstanceOf(WorkspaceException.class)
                .extracting(exception -> ((WorkspaceException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.WORKSPACE_MATERIAL_LIST_LIMIT);
    }

    @Test
    void shouldReturnIndependentResultsWithoutOverwritingExistingMaterial() throws Exception {
        Path raw = Files.createDirectories(workspaceRoot.resolve("references/raw"));
        Files.writeString(raw.resolve("same.md"), "existing");
        AuthenticatedUser actor = Mockito.mock(AuthenticatedUser.class);

        WorkspaceMaterialUploadResponse result = service.upload(actor, WORKSPACE_ID, List.of(
                new MockMultipartFile("files", "same.md", "text/markdown", "replacement".getBytes()),
                new MockMultipartFile("files", "new.md", "text/markdown", "new".getBytes()),
                new MockMultipartFile("files", "../escape.md", "text/markdown", "escape".getBytes())));

        assertThat(result.uploadedCount()).isEqualTo(1);
        assertThat(result.failedCount()).isEqualTo(2);
        assertThat(result.files()).extracting(item -> item.status())
                .containsExactly(WorkspaceMaterialUploadStatus.FAILED,
                        WorkspaceMaterialUploadStatus.UPLOADED,
                        WorkspaceMaterialUploadStatus.FAILED);
        assertThat(result.files().get(0).errorCode()).isEqualTo(ApiErrorCode.CONFLICT.code());
        assertThat(result.files().get(2).errorCode()).isEqualTo(ApiErrorCode.PATH_OUT_OF_BOUND.code());
        assertThat(Files.readString(raw.resolve("same.md"))).isEqualTo("existing");
        assertThat(Files.readString(raw.resolve("new.md"))).isEqualTo("new");
        verify(syncService).enqueueFileChange(
                eq(PLATFORM_ID), eq(WORKSPACE_ID), any(), eq("references/raw/new.md"),
                eq(WorkspaceSyncOperation.UPSERT));
    }

    @Test
    void shouldRemoveMaterialWhenSyncOutboxFailsAndAllowRetry() throws Exception {
        AuthenticatedUser actor = Mockito.mock(AuthenticatedUser.class);
        when(syncService.enqueueFileChange(any(), eq(WORKSPACE_ID), any(), any(),
                eq(WorkspaceSyncOperation.UPSERT))).thenThrow(new RuntimeException("db unavailable"));

        WorkspaceMaterialUploadResponse failed = service.upload(actor, WORKSPACE_ID, List.of(
                new MockMultipartFile("files", "retry.md", "text/markdown", "retry".getBytes())));

        assertThat(failed.failedCount()).isEqualTo(1);
        assertThat(failed.files().getFirst().errorCode()).isEqualTo(ApiErrorCode.INTERNAL_ERROR.code());
        assertThat(Files.exists(workspaceRoot.resolve("references/raw/retry.md"))).isFalse();

        when(syncService.enqueueFileChange(any(), eq(WORKSPACE_ID), any(), any(),
                eq(WorkspaceSyncOperation.UPSERT))).thenReturn(Optional.of(Mockito.mock(WorkspaceSyncEntry.class)));
        WorkspaceMaterialUploadResponse retried = service.upload(actor, WORKSPACE_ID, List.of(
                new MockMultipartFile("files", "retry.md", "text/markdown", "retry".getBytes())));

        assertThat(retried.uploadedCount()).isEqualTo(1);
        assertThat(Files.exists(workspaceRoot.resolve("references/raw/retry.md"))).isTrue();
        verify(syncService, Mockito.times(2)).enqueueFileChange(
                eq(PLATFORM_ID), eq(WORKSPACE_ID), any(), eq("references/raw/retry.md"),
                eq(WorkspaceSyncOperation.UPSERT));
    }

    @Test
    void shouldAcceptArbitraryMaterialFileTypesWithoutConversion() {
        AuthenticatedUser actor = Mockito.mock(AuthenticatedUser.class);

        WorkspaceMaterialUploadResponse result = service.upload(actor, WORKSPACE_ID, List.of(
                new MockMultipartFile("files", "brief.pdf", "application/pdf", new byte[] {1, 2}),
                new MockMultipartFile("files", "diagram.png", "image/png", new byte[] {3, 4}),
                new MockMultipartFile("files", "bundle.zip", "application/zip", new byte[] {5, 6})));

        assertThat(result.uploadedCount()).isEqualTo(3);
        assertThat(result.files()).allMatch(file -> file.status()
                == WorkspaceMaterialUploadStatus.UPLOADED);
        assertThat(Files.exists(workspaceRoot.resolve("references/raw/brief.pdf"))).isTrue();
        assertThat(Files.exists(workspaceRoot.resolve("references/raw/diagram.png"))).isTrue();
        assertThat(Files.exists(workspaceRoot.resolve("references/raw/bundle.zip"))).isTrue();
    }
}
