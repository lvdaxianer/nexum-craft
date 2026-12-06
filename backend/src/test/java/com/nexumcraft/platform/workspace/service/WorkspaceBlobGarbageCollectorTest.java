package com.nexumcraft.platform.workspace.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.workspace.domain.WorkspaceBlobObject;
import com.nexumcraft.platform.workspace.repository.WorkspaceBlobObjectRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.domain.Pageable;

/**
 * 验证 workspace blob GC 的平台、引用计数和失败保留边界。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
class WorkspaceBlobGarbageCollectorTest {
    /** 验证宽限期后只删除无引用候选，并同步删除数据库索引。 */
    @Test
    void shouldDeleteExpiredUnreferencedBlob() {
        WorkspaceBlobObjectRepository repository = Mockito.mock(WorkspaceBlobObjectRepository.class);
        WorkspaceBlobStore store = Mockito.mock(WorkspaceBlobStore.class);
        WorkspaceBlobObject blob = WorkspaceBlobObject.create("platform-a", hash('a'), 10L);
        when(repository.findByPlatformIdAndRefCountAndUpdatedAtBeforeOrderByUpdatedAtAsc(
                any(), any(Integer.class), any(), any(Pageable.class)))
                .thenReturn(List.of(blob));
        WorkspaceBlobGarbageCollector collector = new WorkspaceBlobGarbageCollector(
                repository, store, 100);

        int deleted = collector.collect("platform-a", Instant.now().plusSeconds(1));

        assertThat(deleted).isEqualTo(1);
        verify(store).delete("platform-a", hash('a'));
        verify(repository).delete(blob);
    }

    /** 存储删除失败时不得删除数据库索引，保留后续 GC 重试机会。 */
    @Test
    void shouldKeepIndexWhenBlobDeleteFails() {
        WorkspaceBlobObjectRepository repository = Mockito.mock(WorkspaceBlobObjectRepository.class);
        WorkspaceBlobStore store = Mockito.mock(WorkspaceBlobStore.class);
        WorkspaceBlobObject blob = WorkspaceBlobObject.create("platform-a", hash('b'), 10L);
        when(repository.findByPlatformIdAndRefCountAndUpdatedAtBeforeOrderByUpdatedAtAsc(
                any(), any(Integer.class), any(), any(Pageable.class)))
                .thenReturn(List.of(blob));
        Mockito.doThrow(new WorkspaceBlobStorageException()).when(store)
                .delete("platform-a", hash('b'));
        WorkspaceBlobGarbageCollector collector = new WorkspaceBlobGarbageCollector(
                repository, store, 100);

        assertThatThrownBy(() -> collector.collect("platform-a", Instant.now().plusSeconds(1)))
                .isInstanceOf(WorkspaceBlobStorageException.class);
        verify(repository, never()).delete(any(WorkspaceBlobObject.class));
    }

    private static String hash(char value) {
        return String.valueOf(value).repeat(64);
    }
}
