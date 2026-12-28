package com.nexumcraft.platform.workspace.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceBlobObject;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersion;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionFile;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionKind;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceBlobObjectRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionFileRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionRepository;
import com.nexumcraft.platform.workspace.web.WorkspaceVersionCreateRequest;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

/**
 * 验证 baseline/manual 版本上限、无变化和不可变边界。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
class WorkspaceVersionLifecycleServiceTest {
    private static final String PLATFORM_ID = "platform-a";
    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final String OLD_HASH = "a".repeat(64);
    private static final String NEW_HASH = "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824";

    private PlatformProperties platformProperties;
    private WorkspaceAccessPolicy accessPolicy;
    private WorkspaceRepository workspaceRepository;
    private WorkspaceVersionRepository versionRepository;
    private WorkspaceVersionFileRepository fileRepository;
    private WorkspaceBlobObjectRepository blobRepository;
    private WorkspaceManifestBuilder manifestBuilder;
    private WorkspaceVersionManifestStore manifestStore;
    private WorkspaceBlobStore blobStore;
    private WorkspaceVersionProperties properties;
    private WorkspaceVersionLifecycleService service;
    private WorkspaceConfiguration workspace;
    private AuthenticatedUser actor;

    @TempDir
    private Path workspaceRoot;

    @BeforeEach
    void setUp() throws Exception {
        platformProperties = new PlatformProperties();
        platformProperties.setPlatformId(PLATFORM_ID);
        accessPolicy = Mockito.mock(WorkspaceAccessPolicy.class);
        workspaceRepository = Mockito.mock(WorkspaceRepository.class);
        versionRepository = Mockito.mock(WorkspaceVersionRepository.class);
        fileRepository = Mockito.mock(WorkspaceVersionFileRepository.class);
        blobRepository = Mockito.mock(WorkspaceBlobObjectRepository.class);
        manifestBuilder = Mockito.mock(WorkspaceManifestBuilder.class);
        manifestStore = Mockito.mock(WorkspaceVersionManifestStore.class);
        blobStore = Mockito.mock(WorkspaceBlobStore.class);
        properties = new WorkspaceVersionProperties();
        service = new WorkspaceVersionLifecycleService(platformProperties, accessPolicy,
                workspaceRepository, versionRepository, fileRepository, blobRepository,
                manifestBuilder, manifestStore, blobStore, properties);
        workspace = Mockito.mock(WorkspaceConfiguration.class);
        when(workspace.getId()).thenReturn(WORKSPACE_ID);
        Path references = workspaceRoot.resolve("references");
        Files.createDirectories(references);
        Files.writeString(references.resolve("a.txt"), "hello");
        when(workspace.getPath()).thenReturn(workspaceRoot.toString());
        when(accessPolicy.requireActiveWorkspace(WORKSPACE_ID)).thenReturn(workspace);
        when(workspaceRepository.findByPlatformIdAndIdForUpdate(PLATFORM_ID, WORKSPACE_ID))
                .thenReturn(Optional.of(workspace));
        actor = new AuthenticatedUser(UUID.randomUUID(), PLATFORM_ID, "alice", Set.of(), Set.of());
        when(accessPolicy.requireActiveWorkspace(actor, WORKSPACE_ID)).thenReturn(workspace);
        when(manifestBuilder.build(any(Path.class))).thenReturn(
                new WorkspaceManifestSnapshot(List.of(
                        new WorkspaceManifestFile("a.txt", NEW_HASH, 5L)), NEW_HASH, 5L));
        when(versionRepository.findByPlatformIdAndWorkspaceIdAndScopeDirAndKindInOrderByVersionNoDesc(
                eq(PLATFORM_ID), eq(WORKSPACE_ID), eq("references"), any()))
                .thenReturn(List.of());
    }

    /** 当前副本与最新版本一致时返回 NO_CHANGES。 */
    @Test
    void shouldRejectManualVersionWithoutChanges() {
        WorkspaceVersion baseline = version(WorkspaceVersionKind.BASELINE, 1, NEW_HASH);
        when(versionRepository.findByPlatformIdAndWorkspaceIdAndScopeDirAndKindInOrderByVersionNoDesc(
                eq(PLATFORM_ID), eq(WORKSPACE_ID), eq("references"),
                eq(List.of(WorkspaceVersionKind.BASELINE)))).thenReturn(List.of(baseline));
        when(versionRepository.findByPlatformIdAndWorkspaceIdAndScopeDirAndKindInOrderByVersionNoDesc(
                eq(PLATFORM_ID), eq(WORKSPACE_ID), eq("references"),
                eq(List.of(WorkspaceVersionKind.BASELINE, WorkspaceVersionKind.MANUAL))))
                .thenReturn(List.of(baseline));

        assertThatThrownBy(() -> service.create(actor, WORKSPACE_ID,
                new WorkspaceVersionCreateRequest("references", "unchanged")))
                .isInstanceOf(WorkspaceException.class)
                .extracting(exception -> ((WorkspaceException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.NO_CHANGES);
        verify(manifestStore, never()).save(any(), any(), any());
    }

    /** 到达默认上限时不得继续生成 manual。 */
    @Test
    void shouldRejectManualVersionAtLimit() {
        properties.setMaxCount(1);
        WorkspaceVersion baseline = version(WorkspaceVersionKind.BASELINE, 1, OLD_HASH);
        when(versionRepository.findByPlatformIdAndWorkspaceIdAndScopeDirAndKindInOrderByVersionNoDesc(
                eq(PLATFORM_ID), eq(WORKSPACE_ID), eq("references"),
                eq(List.of(WorkspaceVersionKind.BASELINE, WorkspaceVersionKind.MANUAL))))
                .thenReturn(List.of(baseline));
        when(versionRepository.findByPlatformIdAndWorkspaceIdAndScopeDirAndKindInOrderByVersionNoDesc(
                eq(PLATFORM_ID), eq(WORKSPACE_ID), eq("references"),
                eq(List.of(WorkspaceVersionKind.BASELINE)))).thenReturn(List.of(baseline));

        assertThatThrownBy(() -> service.create(actor, WORKSPACE_ID,
                new WorkspaceVersionCreateRequest("references", "v2")))
                .isInstanceOf(WorkspaceException.class)
                .extracting(exception -> ((WorkspaceException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.VERSION_LIMIT_REACHED);
    }

    /** baseline 不可删除；manual 可删除并释放 manifest。 */
    @Test
    void shouldProtectBaselineAndDeleteManual() {
        WorkspaceVersion baseline = version(WorkspaceVersionKind.BASELINE, 1, OLD_HASH);
        when(versionRepository.findByPlatformIdAndWorkspaceIdAndId(
                PLATFORM_ID, WORKSPACE_ID, baseline.getId())).thenReturn(Optional.of(baseline));
        assertThatThrownBy(() -> service.delete(WORKSPACE_ID, baseline.getId()))
                .isInstanceOf(WorkspaceException.class)
                .extracting(exception -> ((WorkspaceException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.BASELINE_IMMUTABLE);

        WorkspaceVersion manual = version(WorkspaceVersionKind.MANUAL, 2, NEW_HASH);
        when(versionRepository.findByPlatformIdAndWorkspaceIdAndId(
                PLATFORM_ID, WORKSPACE_ID, manual.getId())).thenReturn(Optional.of(manual));
        service.delete(WORKSPACE_ID, manual.getId());
        verify(manifestStore).release(PLATFORM_ID, manual);
    }

    @Test
    void shouldBatchBlobMetadataForManifestPageAndSkipEmptyPage() {
        WorkspaceVersion version = version(WorkspaceVersionKind.MANUAL, 2, NEW_HASH);
        UUID versionId = version.getId();
        String hash = "b".repeat(64);
        WorkspaceVersionFile file = WorkspaceVersionFile.create(versionId, "a.md", hash, 12);
        when(versionRepository.findByPlatformIdAndWorkspaceIdAndId(
                PLATFORM_ID, WORKSPACE_ID, versionId)).thenReturn(Optional.of(version));
        when(fileRepository.findByVersionId(eq(versionId), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(file), PageRequest.of(0, 50), 1));
        when(blobRepository.findByPlatformIdAndHashIn(PLATFORM_ID, List.of(hash)))
                .thenReturn(List.of(WorkspaceBlobObject.create(PLATFORM_ID, hash, 12)));

        assertThat(service.detail(WORKSPACE_ID, versionId, 0, 50).files().get(0).blobIndexed())
                .isTrue();
        verify(blobRepository).findByPlatformIdAndHashIn(PLATFORM_ID, List.of(hash));

        Mockito.reset(blobRepository);
        when(fileRepository.findByVersionId(eq(versionId), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(1, 50), 1));
        assertThat(service.detail(WORKSPACE_ID, versionId, 1, 50).files()).isEmpty();
        verify(blobRepository, never()).findByPlatformIdAndHashIn(any(), any());
    }

    @Test
    void shouldReadVersionHistoryThroughRepositoryPage() {
        WorkspaceVersion manual = version(WorkspaceVersionKind.MANUAL, 3, NEW_HASH);
        when(versionRepository.findByPlatformIdAndWorkspaceIdAndScopeDirAndKindInOrderByVersionNoDesc(
                eq(PLATFORM_ID), eq(WORKSPACE_ID), eq("references"), any(), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(manual), PageRequest.of(1, 1), 3));

        var response = service.list(WORKSPACE_ID, "references", 1, 1);

        assertThat(response.items()).hasSize(1);
        assertThat(response.items().get(0).versionNo()).isEqualTo(3);
        assertThat(response.totalElements()).isEqualTo(3);
        assertThat(response.totalPages()).isEqualTo(3);
        verify(versionRepository).findByPlatformIdAndWorkspaceIdAndScopeDirAndKindInOrderByVersionNoDesc(
                eq(PLATFORM_ID), eq(WORKSPACE_ID), eq("references"), any(), any(PageRequest.class));
        verify(versionRepository, never())
                .findByPlatformIdAndWorkspaceIdAndScopeDirAndKindInOrderByVersionNoDesc(
                        any(), any(), any(), any());
    }

    /** 配置自动轮转时只淘汰最旧的 manual，不触碰 baseline。 */
    @Test
    void shouldAutoRotateOldestManualAtLimit() {
        properties.setMaxCount(2);
        properties.setOnLimit("auto-rotate");
        WorkspaceVersion baseline = version(WorkspaceVersionKind.BASELINE, 1, OLD_HASH);
        WorkspaceVersion manual = version(WorkspaceVersionKind.MANUAL, 2, OLD_HASH);
        when(versionRepository.findByPlatformIdAndWorkspaceIdAndScopeDirAndKindInOrderByVersionNoDesc(
                eq(PLATFORM_ID), eq(WORKSPACE_ID), eq("references"),
                eq(List.of(WorkspaceVersionKind.BASELINE)))).thenReturn(List.of(baseline));
        when(versionRepository.findByPlatformIdAndWorkspaceIdAndScopeDirAndKindInOrderByVersionNoDesc(
                eq(PLATFORM_ID), eq(WORKSPACE_ID), eq("references"),
                eq(List.of(WorkspaceVersionKind.BASELINE, WorkspaceVersionKind.MANUAL))))
                .thenReturn(List.of(manual, baseline), List.of(baseline));
        WorkspaceVersion rotated = version(WorkspaceVersionKind.MANUAL, 2, NEW_HASH);
        when(manifestStore.save(eq(PLATFORM_ID), any(), any())).thenReturn(rotated);

        service.create(actor, WORKSPACE_ID,
                new WorkspaceVersionCreateRequest("references", "rotated"));

        verify(manifestStore).release(PLATFORM_ID, manual);
        verify(manifestStore).save(eq(PLATFORM_ID), any(), any());
    }

    /** 访问策略拒绝跨平台工作区时不查询版本数据。 */
    @Test
    void shouldHideVersionsOutsideCurrentPlatform() {
        UUID foreignWorkspaceId = UUID.randomUUID();
        when(accessPolicy.requireActiveWorkspace(foreignWorkspaceId))
                .thenThrow(new WorkspaceException(ApiErrorCode.NOT_FOUND));

        assertThatThrownBy(() -> service.list(foreignWorkspaceId, "references", 0, 20))
                .isInstanceOf(WorkspaceException.class)
                .extracting(exception -> ((WorkspaceException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.NOT_FOUND);
        verify(versionRepository, never())
                .findByPlatformIdAndWorkspaceIdAndScopeDirAndKindInOrderByVersionNoDesc(
                        any(), any(), any(), any());
    }

    private WorkspaceVersion version(WorkspaceVersionKind kind, int number, String hash) {
        WorkspaceVersion version = Mockito.mock(WorkspaceVersion.class);
        when(version.getId()).thenReturn(UUID.randomUUID());
        when(version.getWorkspaceId()).thenReturn(WORKSPACE_ID);
        when(version.getScopeDir()).thenReturn("references");
        when(version.getKind()).thenReturn(kind);
        when(version.getVersionNo()).thenReturn(number);
        when(version.getManifestHash()).thenReturn(hash);
        return version;
    }
}
