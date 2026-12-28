package com.nexumcraft.platform.workspace.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.workspace.domain.WorkspaceBlobObject;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersion;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionKind;
import com.nexumcraft.platform.workspace.repository.WorkspaceBlobObjectRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionFileRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionRepository;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * 验证 checkpoint 的 manifest 幂等、旧 checkpoint 淘汰和 blob 引用计数。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
class WorkspaceCheckpointServiceTest {
    private static final String PLATFORM_ID = "platform-a";
    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final String HASH = "a".repeat(64);

    private WorkspaceRepository workspaceRepository;
    private WorkspaceVersionRepository versionRepository;
    private WorkspaceVersionFileRepository fileRepository;
    private WorkspaceBlobObjectRepository blobRepository;
    private WorkspaceManifestBuilder manifestBuilder;
    private WorkspaceCheckpointService service;

    @BeforeEach
    void setUp() {
        workspaceRepository = Mockito.mock(WorkspaceRepository.class);
        versionRepository = Mockito.mock(WorkspaceVersionRepository.class);
        fileRepository = Mockito.mock(WorkspaceVersionFileRepository.class);
        blobRepository = Mockito.mock(WorkspaceBlobObjectRepository.class);
        manifestBuilder = Mockito.mock(WorkspaceManifestBuilder.class);
        service = new WorkspaceCheckpointService(workspaceRepository, versionRepository,
                fileRepository, blobRepository, manifestBuilder);
        when(workspaceRepository.findByPlatformIdAndIdForUpdate(PLATFORM_ID, WORKSPACE_ID))
                .thenReturn(Optional.of(Mockito.mock(WorkspaceConfiguration.class)));
    }

    /** 相同 manifest 不应生成新 checkpoint，也不应改变引用计数。 */
    @Test
    void shouldSkipUnchangedManifest() {
        WorkspaceManifestSnapshot snapshot = new WorkspaceManifestSnapshot(
                List.of(new WorkspaceManifestFile("a.txt", HASH, 1L)), HASH, 1L);
        WorkspaceVersion existing = Mockito.mock(WorkspaceVersion.class);
        when(existing.getManifestHash()).thenReturn(HASH);
        when(versionRepository.findByPlatformIdAndWorkspaceIdAndScopeDirAndKindOrderByCreatedAtDesc(
                PLATFORM_ID, WORKSPACE_ID, "references", WorkspaceVersionKind.CHECKPOINT))
                .thenReturn(List.of(existing));
        when(versionRepository.findByPlatformIdAndWorkspaceIdAndScopeDirAndKindOrderByCreatedAtDesc(
                PLATFORM_ID, WORKSPACE_ID, "references", WorkspaceVersionKind.BASELINE))
                .thenReturn(List.of(existing));
        when(manifestBuilder.build(any(Path.class))).thenReturn(snapshot);

        assertThat(service.checkpoint(PLATFORM_ID, WORKSPACE_ID, "references", Path.of("references")))
                .isEmpty();

        verify(versionRepository, never()).saveAndFlush(any());
        verify(blobRepository, never()).save(any());
    }

    /** 新 manifest 应释放旧 checkpoint 引用，并提交新的完整清单。 */
    @Test
    void shouldReplacePreviousCheckpointAndRetainBlobReference() {
        String oldHash = "b".repeat(64);
        String newHash = "c".repeat(64);
        WorkspaceManifestSnapshot snapshot = new WorkspaceManifestSnapshot(
                List.of(new WorkspaceManifestFile("new.txt", newHash, 2L)), newHash, 2L);
        WorkspaceVersion existing = Mockito.mock(WorkspaceVersion.class);
        UUID oldVersionId = UUID.randomUUID();
        when(existing.getManifestHash()).thenReturn(oldHash);
        when(existing.getId()).thenReturn(oldVersionId);
        when(versionRepository.findByPlatformIdAndWorkspaceIdAndScopeDirAndKindOrderByCreatedAtDesc(
                PLATFORM_ID, WORKSPACE_ID, "references", WorkspaceVersionKind.CHECKPOINT))
                .thenReturn(List.of(existing));
        when(fileRepository.findByVersionIdOrderByPath(oldVersionId)).thenReturn(List.of());
        when(manifestBuilder.build(any(Path.class))).thenReturn(snapshot);
        WorkspaceVersion saved = Mockito.mock(WorkspaceVersion.class);
        when(saved.getId()).thenReturn(UUID.randomUUID());
        when(versionRepository.saveAndFlush(any(WorkspaceVersion.class))).thenReturn(saved);
        when(blobRepository.findById(any())).thenReturn(Optional.empty());

        assertThat(service.checkpoint(PLATFORM_ID, WORKSPACE_ID, "references", Path.of("references")))
                .contains(saved);

        verify(versionRepository).delete(existing);
        verify(versionRepository, org.mockito.Mockito.times(2))
                .saveAndFlush(any(WorkspaceVersion.class));
        verify(fileRepository, org.mockito.Mockito.times(2)).saveAll(any());
        verify(blobRepository, org.mockito.Mockito.times(2)).saveAll(any());
    }
}
