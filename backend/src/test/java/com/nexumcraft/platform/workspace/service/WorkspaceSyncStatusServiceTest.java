package com.nexumcraft.platform.workspace.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncEntry;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncOperation;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncStatus;
import com.nexumcraft.platform.workspace.web.WorkspaceSyncRetryResponse;
import com.nexumcraft.platform.workspace.web.WorkspaceSyncStatusResponse;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * 验证同步状态聚合、失败常驻和指定 scope 重试的服务契约。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
class WorkspaceSyncStatusServiceTest {
    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final String PLATFORM_ID = "platform-a";

    private PlatformProperties platformProperties;
    private WorkspaceAccessPolicy accessPolicy;
    private com.nexumcraft.platform.workspace.repository.WorkspaceSyncEntryRepository repository;
    private WorkspaceSyncWorker worker;
    private WorkspaceSyncStatusService service;

    @BeforeEach
    void setUp() {
        platformProperties = new PlatformProperties();
        platformProperties.setPlatformId(PLATFORM_ID);
        accessPolicy = Mockito.mock(WorkspaceAccessPolicy.class);
        repository = Mockito.mock(
                com.nexumcraft.platform.workspace.repository.WorkspaceSyncEntryRepository.class);
        worker = Mockito.mock(WorkspaceSyncWorker.class);
        service = new WorkspaceSyncStatusService(platformProperties, accessPolicy, repository, worker);
        when(repository.countByPlatformIdAndWorkspaceIdAndScopeDirAndStatusIn(
                any(), any(), any(), any())).thenReturn(0L);
        when(repository.countByPlatformIdAndWorkspaceIdAndScopeDirAndStatus(
                any(), any(), any(), any())).thenReturn(0L);
        when(repository.findTopByPlatformIdAndWorkspaceIdAndScopeDirAndStatusOrderByUpdatedAtDesc(
                any(), any(), any(), any())).thenReturn(Optional.empty());
    }

    /** 状态应区分同步中、失败和已同步，并保留最后成功时间。 */
    @Test
    void shouldAggregateSyncStatePerScope() {
        WorkspaceSyncEntry done = WorkspaceSyncEntry.create(
                PLATFORM_ID, WORKSPACE_ID, "references", WorkspaceSyncOperation.DELETE,
                "old.md", null);
        done.markUploading();
        done.markDone();
        WorkspaceSyncEntry failed = WorkspaceSyncEntry.create(
                PLATFORM_ID, WORKSPACE_ID, "artifacts", WorkspaceSyncOperation.DELETE,
                "build.zip", null);
        failed.markUploading();
        failed.markFailed();
        when(repository.countByPlatformIdAndWorkspaceIdAndScopeDirAndStatusIn(
                PLATFORM_ID, WORKSPACE_ID, "references", List.of(
                        WorkspaceSyncStatus.PENDING, WorkspaceSyncStatus.UPLOADING))).thenReturn(0L);
        when(repository.countByPlatformIdAndWorkspaceIdAndScopeDirAndStatus(
                PLATFORM_ID, WORKSPACE_ID, "references", WorkspaceSyncStatus.FAILED)).thenReturn(0L);
        when(repository.findTopByPlatformIdAndWorkspaceIdAndScopeDirAndStatusOrderByUpdatedAtDesc(
                PLATFORM_ID, WORKSPACE_ID, "references", WorkspaceSyncStatus.DONE))
                .thenReturn(Optional.of(done));
        when(repository.countByPlatformIdAndWorkspaceIdAndScopeDirAndStatusIn(
                PLATFORM_ID, WORKSPACE_ID, "artifacts", List.of(
                        WorkspaceSyncStatus.PENDING, WorkspaceSyncStatus.UPLOADING))).thenReturn(0L);
        when(repository.countByPlatformIdAndWorkspaceIdAndScopeDirAndStatus(
                PLATFORM_ID, WORKSPACE_ID, "artifacts", WorkspaceSyncStatus.FAILED)).thenReturn(1L);
        when(repository.findTopByPlatformIdAndWorkspaceIdAndScopeDirAndStatusOrderByUpdatedAtDesc(
                PLATFORM_ID, WORKSPACE_ID, "artifacts", WorkspaceSyncStatus.DONE))
                .thenReturn(Optional.empty());

        List<WorkspaceSyncStatusResponse> statuses = service.status(WORKSPACE_ID);

        assertThat(statuses).extracting(WorkspaceSyncStatusResponse::state)
                .containsExactly("synced", "failed", "synced");
        assertThat(statuses.getFirst().lastSyncedAt()).isNotNull();
        assertThat(statuses.get(1).failedCount()).isEqualTo(1L);
    }

    /** 重试请求只能重置指定 scope，并返回重试数量。 */
    @Test
    void shouldRetryOnlyRequestedScope() {
        when(worker.retryFailed(PLATFORM_ID, WORKSPACE_ID, "references")).thenReturn(2);

        WorkspaceSyncRetryResponse response = service.retry(WORKSPACE_ID, "references");

        assertThat(response.scopeDir()).isEqualTo("references");
        assertThat(response.retriedCount()).isEqualTo(2);
        verify(worker).retryFailed(PLATFORM_ID, WORKSPACE_ID, "references");
        verify(worker, never()).retryFailed(PLATFORM_ID, WORKSPACE_ID, "artifacts");
    }

    /** 非法 scope 必须返回稳定校验错误，不得触碰 worker。 */
    @Test
    void shouldRejectUnmanagedScope() {
        assertThatThrownBy(() -> service.retry(WORKSPACE_ID, "other"))
                .isInstanceOf(WorkspaceException.class)
                .extracting(exception -> ((WorkspaceException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.VALIDATION_ERROR);
        verify(worker, never()).retryFailed(any(), any(), any());
    }
}
