package com.nexumcraft.platform.workspace.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.lvdaxianer.dinghai.filestorage.core.DownloadObject;
import io.github.lvdaxianer.dinghai.filestorage.core.FileStorage;
import io.github.lvdaxianer.dinghai.filestorage.core.ObjectKey;
import io.github.lvdaxianer.dinghai.filestorage.core.ObjectMetadata;
import io.github.lvdaxianer.dinghai.filestorage.core.UploadRequest;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * 验证 workspace blob 的 hash 对象 Key、幂等上传和下载句柄释放。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
class DinghaiWorkspaceBlobStoreTest {
    private static final String PLATFORM_ID = "platform-a";
    private static final String HASH = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

    /** 验证同一平台和 hash 的重复写入不会覆盖既有 blob。 */
    @Test
    void shouldUseHashAddressedKeyAndSkipDuplicateUpload() {
        FileStorage fileStorage = Mockito.mock(FileStorage.class);
        ObjectKey key = ObjectKey.of(
                "workspace-versions/platform-a/01/23/" + HASH);
        ObjectMetadata metadata = new ObjectMetadata(key, 3L, "text/plain", "etag", Instant.now());
        when(fileStorage.exists(key)).thenReturn(false, true);
        when(fileStorage.put(any())).thenReturn(metadata);
        when(fileStorage.stat(key)).thenReturn(Optional.of(metadata));
        DinghaiWorkspaceBlobStore store = new DinghaiWorkspaceBlobStore(fileStorage);

        StoredWorkspaceBlob first = store.store(PLATFORM_ID, HASH,
                new ByteArrayInputStream(new byte[] {1, 2, 3}), 3L, "text/plain");
        StoredWorkspaceBlob second = store.store(PLATFORM_ID, HASH,
                new ByteArrayInputStream(new byte[] {4, 5, 6}), 3L, "text/plain");

        assertThat(first.objectKey()).isEqualTo(key.value());
        assertThat(second).isEqualTo(first);
        verify(fileStorage).put(any(UploadRequest.class));
    }

    /** 验证打开 blob 后关闭业务下载流会释放 Dinghai 句柄。 */
    @Test
    void shouldOpenAndCloseDownloadObject() throws Exception {
        FileStorage fileStorage = Mockito.mock(FileStorage.class);
        ObjectKey key = ObjectKey.of("workspace-versions/platform-a/01/23/" + HASH);
        DownloadObject download = Mockito.mock(DownloadObject.class);
        when(download.inputStream()).thenReturn(new ByteArrayInputStream(new byte[] {1, 2, 3}));
        when(download.metadata()).thenReturn(
                new ObjectMetadata(key, 3L, "text/plain", "etag", Instant.now()));
        when(fileStorage.get(key)).thenReturn(Optional.of(download));

        WorkspaceBlobDownload result = new DinghaiWorkspaceBlobStore(fileStorage)
                .open(PLATFORM_ID, HASH);

        assertThat(result.contentLength()).isEqualTo(3L);
        assertThat(result.contentType()).isEqualTo("text/plain");
        result.close();
        verify(download).close();
    }
}
