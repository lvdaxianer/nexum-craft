package com.nexumcraft.platform.workspace.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersion;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionFile;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionKind;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionFileRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionRepository;
import com.nexumcraft.platform.workspace.web.WorkspaceDiffContentResponse;
import com.nexumcraft.platform.workspace.web.WorkspaceDiffFileResponse;
import com.nexumcraft.platform.workspace.web.WorkspaceDiffListResponse;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

/** 验证版本与当前工作副本的文件级差异契约。 */
class WorkspaceDiffServiceTest {
    private static final String PLATFORM_ID = "platform-a";
    private static final UUID WORKSPACE_ID = UUID.randomUUID();
    private static final UUID BASELINE_ID = UUID.randomUUID();
    private static final UUID MANUAL_ID = UUID.randomUUID();
    private static final String OLD_TEXT_HASH = "a".repeat(64);
    private static final String NEW_TEXT_HASH = "b".repeat(64);
    private static final String ADDED_HASH = "c".repeat(64);
    private static final String BINARY_HASH = "d".repeat(64);
    private static final String LIVE_BINARY_HASH = "g".repeat(64);

    @TempDir
    private Path workspaceRoot;

    private WorkspaceAccessPolicy accessPolicy;
    private WorkspaceVersionRepository versionRepository;
    private WorkspaceVersionFileRepository fileRepository;
    private WorkspaceManifestBuilder manifestBuilder;
    private WorkspaceBlobStore blobStore;
    private WorkspaceVersionProperties properties;
    private WorkspaceDiffService service;
    private WorkspaceVersion baseline;
    private WorkspaceVersion manual;

    @BeforeEach
    void setUp() throws Exception {
        PlatformProperties platformProperties = new PlatformProperties();
        platformProperties.setPlatformId(PLATFORM_ID);
        accessPolicy = Mockito.mock(WorkspaceAccessPolicy.class);
        versionRepository = Mockito.mock(WorkspaceVersionRepository.class);
        fileRepository = Mockito.mock(WorkspaceVersionFileRepository.class);
        manifestBuilder = Mockito.mock(WorkspaceManifestBuilder.class);
        blobStore = Mockito.mock(WorkspaceBlobStore.class);
        properties = new WorkspaceVersionProperties();
        WorkspaceConfiguration workspace = Mockito.mock(WorkspaceConfiguration.class);
        when(workspace.getId()).thenReturn(WORKSPACE_ID);
        when(workspace.getPath()).thenReturn(workspaceRoot.toString());
        when(accessPolicy.requireActiveWorkspace(WORKSPACE_ID)).thenReturn(workspace);

        Path references = Files.createDirectories(workspaceRoot.resolve("references"));
        Files.writeString(references.resolve("changed.txt"), "one\ntwo\nthree\n");
        Files.writeString(references.resolve("added.md"), "new\n");
        Files.write(references.resolve("image.bin"), new byte[] {0, 1, 2, 3});
        when(manifestBuilder.build(references)).thenReturn(new WorkspaceManifestSnapshot(List.of(
                new WorkspaceManifestFile("added.md", ADDED_HASH, 4),
                new WorkspaceManifestFile("changed.txt", NEW_TEXT_HASH, 14),
                new WorkspaceManifestFile("image.bin", LIVE_BINARY_HASH, 4)),
                "live-manifest", 22));

        baseline = version(BASELINE_ID, WorkspaceVersionKind.BASELINE, 1);
        manual = version(MANUAL_ID, WorkspaceVersionKind.MANUAL, 2);
        when(versionRepository
                .findByPlatformIdAndWorkspaceIdAndScopeDirAndKindInOrderByVersionNoDesc(
                        eq(PLATFORM_ID), eq(WORKSPACE_ID), eq("references"), any()))
                .thenReturn(List.of(manual, baseline));
        when(fileRepository.findByVersionId(eq(BASELINE_ID), any(PageRequest.class))).thenReturn(
                new PageImpl<>(List.of(
                WorkspaceVersionFile.create(BASELINE_ID, "changed.txt", OLD_TEXT_HASH, 8),
                WorkspaceVersionFile.create(BASELINE_ID, "removed.txt", OLD_TEXT_HASH, 8),
                WorkspaceVersionFile.create(BASELINE_ID, "image.bin", BINARY_HASH, 4))));
        when(fileRepository.findByVersionId(eq(MANUAL_ID), any(PageRequest.class))).thenReturn(
                new PageImpl<>(List.of(
                WorkspaceVersionFile.create(MANUAL_ID, "changed.txt", NEW_TEXT_HASH, 14),
                WorkspaceVersionFile.create(MANUAL_ID, "added.md", ADDED_HASH, 4),
                WorkspaceVersionFile.create(MANUAL_ID, "image.bin", "e".repeat(64), 5))));
        when(blobStore.open(eq(PLATFORM_ID), eq(OLD_TEXT_HASH)))
                .thenReturn(download("one\ntwo\n"));
        when(blobStore.open(eq(PLATFORM_ID), eq(NEW_TEXT_HASH)))
                .thenReturn(download("one\ntwo\nthree\n"));
        when(blobStore.open(eq(PLATFORM_ID), eq(ADDED_HASH)))
                .thenReturn(download("new\n"));
        when(blobStore.open(eq(PLATFORM_ID), eq(BINARY_HASH)))
                .thenReturn(download(new byte[] {0, 1, 2, 3}));
        when(blobStore.open(eq(PLATFORM_ID), eq("e".repeat(64))))
                .thenReturn(download(new byte[] {0, 4, 5, 6, 7}));

        service = new WorkspaceDiffService(platformProperties, accessPolicy, versionRepository,
                fileRepository, manifestBuilder, blobStore, properties);
    }

    @Test
    void shouldReportAddedModifiedDeletedAndBinaryFiles() {
        WorkspaceDiffListResponse response = service.list(
                WORKSPACE_ID, "references", "v1", "v2", 0, 20);

        assertThat(response.totalElements()).isEqualTo(4);
        assertThat(response.items()).extracting(WorkspaceDiffFileResponse::path)
                .containsExactly("added.md", "changed.txt", "image.bin", "removed.txt");
        WorkspaceDiffFileResponse changed = response.items().get(1);
        assertThat(changed.changeType()).isEqualTo("modified");
        assertThat(changed.addLines()).isZero();
        assertThat(changed.delLines()).isEqualTo(0);
        assertThat(changed.contentDeferred()).isTrue();
        WorkspaceDiffFileResponse binary = response.items().get(2);
        assertThat(binary.binary()).isFalse();
        assertThat(binary.sizeFrom()).isEqualTo(4);
        assertThat(binary.sizeTo()).isEqualTo(5);
        org.mockito.Mockito.verify(blobStore, org.mockito.Mockito.never()).open(any(), any());
    }

    @Test
    void shouldCompareLiveWorkspaceAndPaginate() {
        WorkspaceDiffListResponse response = service.list(
                WORKSPACE_ID, "references", "v1", "current", 1, 2);

        assertThat(response.page()).isEqualTo(1);
        assertThat(response.size()).isEqualTo(2);
        assertThat(response.totalElements()).isEqualTo(4);
        assertThat(response.items()).extracting(WorkspaceDiffFileResponse::path)
                .containsExactly("image.bin", "removed.txt");
    }

    @Test
    void shouldRejectDiffWhenManifestBoundaryIsExceeded() {
        properties.setMaxManifestFiles(2);

        assertThatThrownBy(() -> service.list(
                WORKSPACE_ID, "references", "v1", "v2", 0, 20))
                .isInstanceOf(WorkspaceException.class)
                .extracting(exception -> ((WorkspaceException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.WORKSPACE_DIFF_LIMIT);
    }

    @Test
    void shouldTranslateCurrentManifestLimitToStableDiffError() {
        when(manifestBuilder.build(any(Path.class)))
                .thenThrow(new IllegalArgumentException("workspace manifest file limit exceeded"));

        assertThatThrownBy(() -> service.list(
                WORKSPACE_ID, "references", "v1", "current", 0, 20))
                .isInstanceOf(WorkspaceException.class)
                .extracting(exception -> ((WorkspaceException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.WORKSPACE_DIFF_LIMIT);
    }

    @Test
    void shouldReturnTextContentAndRejectUnsafePath() {
        WorkspaceDiffContentResponse response = service.file(
                WORKSPACE_ID, "references", "v1", "v2", "changed.txt");

        assertThat(response.fromContent()).isEqualTo("one\ntwo\n");
        assertThat(response.toContent()).isEqualTo("one\ntwo\nthree\n");
        assertThat(response.truncated()).isFalse();
        assertThat(response.binary()).isFalse();

        assertThatThrownBy(() -> service.file(
                WORKSPACE_ID, "references", "v1", "v2", "../secret.txt"))
                .isInstanceOf(WorkspaceException.class)
                .extracting(exception -> ((WorkspaceException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.VALIDATION_ERROR);
    }

    @Test
    void shouldMarkOversizedTextAsTruncatedWithoutContent() throws Exception {
        String hash = "f".repeat(64);
        byte[] large = new byte[2 * 1024 * 1024 + 1];
        java.util.Arrays.fill(large, (byte) 'x');
        when(fileRepository.findByVersionId(eq(BASELINE_ID), any(PageRequest.class))).thenReturn(
                new PageImpl<>(List.of(
                WorkspaceVersionFile.create(BASELINE_ID, "large.txt", hash, large.length))));
        when(fileRepository.findByVersionId(eq(MANUAL_ID), any(PageRequest.class))).thenReturn(
                new PageImpl<>(List.of(
                WorkspaceVersionFile.create(MANUAL_ID, "large.txt", "e".repeat(64), large.length))));
        when(blobStore.open(eq(PLATFORM_ID), eq(hash))).thenReturn(download(large));
        when(blobStore.open(eq(PLATFORM_ID), eq("e".repeat(64))))
                .thenReturn(download(large));

        WorkspaceDiffContentResponse response = service.file(
                WORKSPACE_ID, "references", "v1", "v2", "large.txt");

        assertThat(response.truncated()).isTrue();
        assertThat(response.binary()).isFalse();
        assertThat(response.fromContent()).isNull();
        assertThat(response.toContent()).isNull();
    }

    @Test
    void shouldHideForeignWorkspaceBeforeReadingManifest() {
        UUID foreign = UUID.randomUUID();
        when(accessPolicy.requireActiveWorkspace(foreign))
                .thenThrow(new WorkspaceException(ApiErrorCode.NOT_FOUND));

        assertThatThrownBy(() -> service.list(foreign, "references", "v1", "v2", 0, 20))
                .isInstanceOf(WorkspaceException.class)
                .extracting(exception -> ((WorkspaceException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.NOT_FOUND);
    }

    private WorkspaceVersion version(UUID id, WorkspaceVersionKind kind, int versionNo) {
        WorkspaceVersion version = Mockito.mock(WorkspaceVersion.class);
        when(version.getId()).thenReturn(id);
        when(version.getKind()).thenReturn(kind);
        when(version.getVersionNo()).thenReturn(versionNo);
        return version;
    }

    private WorkspaceBlobDownload download(String value) {
        return download(value.getBytes(StandardCharsets.UTF_8));
    }

    private WorkspaceBlobDownload download(byte[] value) {
        return new WorkspaceBlobDownload(new ByteArrayInputStream(value), value.length,
                "application/octet-stream", () -> { });
    }
}
