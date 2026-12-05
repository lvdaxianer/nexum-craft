package com.nexumcraft.platform.skill.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import io.github.lvdaxianer.dinghai.filestorage.core.FileStorage;
import io.github.lvdaxianer.dinghai.filestorage.core.ObjectKey;
import io.github.lvdaxianer.dinghai.filestorage.core.ObjectMetadata;
import io.github.lvdaxianer.dinghai.filestorage.core.UploadRequest;
import java.io.ByteArrayInputStream;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * 验证 Dinghai FileStorage 适配器传递安全对象 Key 和上传元数据。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
class DinghaiSkillFileStorageTest {
    /**
     * 适配器应把 Dinghai 返回的对象摘要传递给业务层。
     */
    @Test
    void shouldDelegateUploadAndReturnStoredMetadata() {
        FileStorage fileStorage = Mockito.mock(FileStorage.class);
        ObjectKey key = ObjectKey.of("skills/platform/resource/v1/package.zip");
        when(fileStorage.put(any())).thenAnswer(invocation -> {
            UploadRequest request = invocation.getArgument(0);
            request.content().readAllBytes();
            return new ObjectMetadata(key, 3L, "application/zip", "etag", Instant.now());
        });
        DinghaiSkillFileStorage storage = new DinghaiSkillFileStorage(fileStorage);

        StoredSkillFile stored = storage.store(
                key.value(), new ByteArrayInputStream(new byte[] {1, 2, 3}), 3L,
                "application/zip");

        assertThat(stored.objectKey()).isEqualTo(key.value());
        assertThat(stored.contentLength()).isEqualTo(3L);
        assertThat(stored.sha256()).isEqualTo(
                "039058c6f2c0cb492c533b0a4d14ef77cc0f78abccced5287d84a1a2011cfb81");
    }
}
