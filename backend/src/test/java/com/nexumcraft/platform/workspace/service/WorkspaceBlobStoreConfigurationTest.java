package com.nexumcraft.platform.workspace.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * 验证 local provider 的 workspace-versions 独立存储通道。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
@SpringBootTest
@ActiveProfiles("test")
class WorkspaceBlobStoreConfigurationTest {
    private static final String PLATFORM_ID = "configuration-platform";

    @TempDir
    static Path storageRoot;

    @Autowired
    private WorkspaceBlobStore blobStore;

    /** 将测试 local provider 指向临时目录，不触碰 Skill 存储目录。 */
    @DynamicPropertySource
    static void registerStorageRoot(DynamicPropertyRegistry registry) {
        registry.add("dinghai.file-storage.buckets.versions.local.root",
                () -> storageRoot.toString());
    }

    /** 验证 blob 可写入、读取、存在性检查和删除。 */
    @Test
    void shouldStoreOpenAndDeleteWithLocalProvider() throws Exception {
        byte[] content = "workspace blob".getBytes();
        String hash = hex(MessageDigest.getInstance("SHA-256").digest(content));

        StoredWorkspaceBlob stored = blobStore.store(PLATFORM_ID, hash,
                new java.io.ByteArrayInputStream(content), content.length, "text/plain");

        assertThat(blobStore.exists(PLATFORM_ID, hash)).isTrue();
        try (WorkspaceBlobDownload download = blobStore.open(PLATFORM_ID, hash)) {
            assertThat(download.content().readAllBytes()).containsExactly(content);
        }
        blobStore.delete(PLATFORM_ID, hash);
        assertThat(blobStore.exists(PLATFORM_ID, hash)).isFalse();
        assertThat(Files.exists(storageRoot)).isTrue();
        assertThat(stored.objectKey()).startsWith("workspace-versions/");
    }

    private static String hex(byte[] bytes) {
        StringBuilder result = new StringBuilder(bytes.length * 2);
        for (byte value : bytes) {
            result.append(String.format("%02x", value));
        }
        return result.toString();
    }
}
