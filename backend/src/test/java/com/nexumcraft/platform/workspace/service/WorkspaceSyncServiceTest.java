package com.nexumcraft.platform.workspace.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.workspace.domain.WorkspaceSyncEntry;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncOperation;
import com.nexumcraft.platform.workspace.repository.WorkspaceSyncEntryRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

/**
 * 验证文件变化进入 workspace sync outbox 的路径、hash 和删除传播。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
class WorkspaceSyncServiceTest {
    private static final String PLATFORM_ID = "platform-a";
    private static final UUID WORKSPACE_ID = UUID.randomUUID();

    @TempDir
    Path workspaceRoot;

    /** upsert 应记录受管目录相对路径和内容 hash。 */
    @Test
    void shouldEnqueueHashedReferenceFile() throws Exception {
        Path file = Files.createDirectories(workspaceRoot.resolve("references"))
                .resolve("需求.md");
        Files.writeString(file, "hello");
        WorkspaceSyncEntryRepository repository = Mockito.mock(WorkspaceSyncEntryRepository.class);
        when(repository.save(any(WorkspaceSyncEntry.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        WorkspaceSyncService service = new WorkspaceSyncService(repository);

        WorkspaceSyncEntry entry = service.enqueueFileChange(
                PLATFORM_ID, WORKSPACE_ID, workspaceRoot, "references/需求.md",
                WorkspaceSyncOperation.UPSERT).orElseThrow();

        assertThat(entry.getScopeDir()).isEqualTo("references");
        assertThat(entry.getPath()).isEqualTo("需求.md");
        assertThat(entry.getBlobHash())
                .isEqualTo("2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824");
        verify(repository).save(any(WorkspaceSyncEntry.class));
    }

    /** 删除事件应允许缺失物理文件，并进入 delete outbox。 */
    @Test
    void shouldEnqueueDeleteWithoutBlobHash() {
        WorkspaceSyncEntryRepository repository = Mockito.mock(WorkspaceSyncEntryRepository.class);
        when(repository.save(any(WorkspaceSyncEntry.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        WorkspaceSyncService service = new WorkspaceSyncService(repository);

        WorkspaceSyncEntry entry = service.enqueueFileChange(
                PLATFORM_ID, WORKSPACE_ID, workspaceRoot, "artifacts/build.zip",
                WorkspaceSyncOperation.DELETE).orElseThrow();

        assertThat(entry.getOperation()).isEqualTo(WorkspaceSyncOperation.DELETE);
        assertThat(entry.getBlobHash()).isNull();
        assertThat(entry.getPath()).isEqualTo("build.zip");
    }

    /** Git 代码文件应进入同步 outbox，Git 元数据和生成目录仍必须忽略。 */
    @Test
    void shouldEnqueueGitCodeButIgnoreGitMetadataAndGeneratedPath() throws Exception {
        WorkspaceSyncEntryRepository repository = Mockito.mock(WorkspaceSyncEntryRepository.class);
        when(repository.save(any(WorkspaceSyncEntry.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        WorkspaceSyncService service = new WorkspaceSyncService(repository);
        Files.createDirectories(workspaceRoot.resolve("git/src"));
        Files.writeString(workspaceRoot.resolve("git/src/App.java"), "class App {}");
        Files.createDirectories(workspaceRoot.resolve("git/target/classes"));
        Files.writeString(workspaceRoot.resolve("git/target/classes/App.class"), "generated");

        assertThat(service.enqueueFileChange(
                PLATFORM_ID, WORKSPACE_ID, workspaceRoot, "git/src/App.java",
                WorkspaceSyncOperation.UPSERT)).isPresent();
        assertThat(service.enqueueFileChange(
                PLATFORM_ID, WORKSPACE_ID, workspaceRoot, "git/.git/index",
                WorkspaceSyncOperation.UPSERT)).isEmpty();
        assertThat(service.enqueueFileChange(
                PLATFORM_ID, WORKSPACE_ID, workspaceRoot, "git/target/classes/App.class",
                WorkspaceSyncOperation.UPSERT)).isEmpty();
        assertThat(service.enqueueFileChange(
                PLATFORM_ID, WORKSPACE_ID, workspaceRoot, "other/notes.txt",
                WorkspaceSyncOperation.UPSERT)).isEmpty();
    }
}
