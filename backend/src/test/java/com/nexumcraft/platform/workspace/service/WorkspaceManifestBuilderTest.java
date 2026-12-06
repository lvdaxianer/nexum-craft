package com.nexumcraft.platform.workspace.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 验证 manifest 稳定排序、临时文件和超大文件排除。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
class WorkspaceManifestBuilderTest {
    @TempDir
    Path scopeRoot;

    /** 超大文件与上传临时文件不得进入 checkpoint manifest。 */
    @Test
    void shouldExcludeOversizedAndTemporaryFiles() throws Exception {
        WorkspaceVersionProperties properties = new WorkspaceVersionProperties();
        properties.setMaxBlobSize(3L);
        WorkspaceManifestBuilder builder = new WorkspaceManifestBuilder(properties);
        Files.writeString(scopeRoot.resolve("keep.txt"), "ok");
        Files.writeString(scopeRoot.resolve("large.bin"), "large");
        Files.writeString(scopeRoot.resolve(".upload-123.tmp"), "temp");
        Files.writeString(scopeRoot.resolve("another.part"), "temp");

        WorkspaceManifestSnapshot snapshot = builder.build(scopeRoot);

        assertThat(snapshot.files()).extracting(WorkspaceManifestFile::path)
                .containsExactly("keep.txt");
        assertThat(snapshot.totalBytes()).isEqualTo(2L);
    }

    /** 文件数量超过保护阈值时应拒绝生成不完整 manifest。 */
    @Test
    void shouldRejectManifestFileCountOverflow() throws Exception {
        WorkspaceVersionProperties properties = new WorkspaceVersionProperties();
        properties.setMaxManifestFiles(1);
        WorkspaceManifestBuilder builder = new WorkspaceManifestBuilder(properties);
        Files.writeString(scopeRoot.resolve("a.txt"), "a");
        Files.writeString(scopeRoot.resolve("b.txt"), "b");

        assertThatThrownBy(() -> builder.build(scopeRoot))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("manifest file limit");
    }

    /** Git 工作树应纳入代码清单，但默认目录和 .gitignore 命中项必须排除。 */
    @Test
    void shouldFilterGitGeneratedDirectoriesAndGitignoreEntries() throws Exception {
        WorkspaceVersionProperties properties = new WorkspaceVersionProperties();
        WorkspaceManifestBuilder builder = new WorkspaceManifestBuilder(properties);
        Files.createDirectories(scopeRoot.resolve(".git"));
        Files.writeString(scopeRoot.resolve(".git/index"), "metadata");
        Files.createDirectories(scopeRoot.resolve("target/classes"));
        Files.createDirectories(scopeRoot.resolve("src"));
        Files.createDirectories(scopeRoot.resolve("logs"));
        Files.writeString(scopeRoot.resolve(".gitignore"), "logs/\n*.local\n");
        Files.writeString(scopeRoot.resolve("target/classes/App.class"), "generated");
        Files.writeString(scopeRoot.resolve("src/App.java"), "class App {}");
        Files.writeString(scopeRoot.resolve("logs/app.log"), "ignored");
        Files.writeString(scopeRoot.resolve("config.local"), "ignored");

        WorkspaceManifestSnapshot snapshot = builder.build(scopeRoot, WorkspaceDirectoryCatalog.GIT);

        assertThat(snapshot.files()).extracting(WorkspaceManifestFile::path)
                .containsExactly(".gitignore", "src/App.java");
    }
}
