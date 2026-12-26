package com.nexumcraft.platform.workspace.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import com.nexumcraft.platform.workspace.domain.WorkspaceStorageMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorkspaceCopyOnWriteStorageTest {
    @TempDir
    Path root;

    @Test
    void reusesSameBaselineAndKeepsFirstWriteIsolated() throws IOException {
        Path source = root.resolve("source");
        Files.createDirectories(source.resolve("src"));
        Files.writeString(source.resolve("src/App.vue"), "<template>base</template>", StandardCharsets.UTF_8);
        WorkspaceCopyOnWriteStorage storage = new WorkspaceCopyOnWriteStorage(root,
                (from, to) -> {
                    Files.copy(from, to);
                    return WorkspaceStorageMode.REFLINK;
                });

        WorkspaceCopyOnWriteStorage.Preparation first = storage.cloneWorkspace(
                source, root.resolve("workspace-1"), "project-1");
        WorkspaceCopyOnWriteStorage.Preparation second = storage.cloneWorkspace(
                source, root.resolve("workspace-2"), "project-1");

        assertThat(second.reused()).isTrue();
        assertThat(second.baselineKey()).isEqualTo(first.baselineKey());
        storage.prepareForWrite(root.resolve("workspace-1/src/App.vue"));
        Files.writeString(root.resolve("workspace-1/src/App.vue"), "<template>changed</template>");

        assertThat(Files.readString(source.resolve("src/App.vue"))).contains("base");
        assertThat(Files.readString(root.resolve("workspace-2/src/App.vue"))).contains("base");
        assertThat(Files.readString(root.resolve("workspace-1/src/App.vue"))).contains("changed");
    }

    @Test
    void usesDifferentBaselineForDifferentBranchContent() throws IOException {
        Path main = root.resolve("main");
        Path feature = root.resolve("feature");
        Files.createDirectories(main);
        Files.createDirectories(feature);
        Files.writeString(main.resolve("app.ts"), "main");
        Files.writeString(feature.resolve("app.ts"), "feature");
        WorkspaceCopyOnWriteStorage storage = new WorkspaceCopyOnWriteStorage(root,
                (from, to) -> {
                    Files.copy(from, to);
                    return WorkspaceStorageMode.REFLINK;
                });

        WorkspaceCopyOnWriteStorage.Preparation mainPreparation = storage.cloneWorkspace(
                main, root.resolve("workspace-main"), "project-1");
        WorkspaceCopyOnWriteStorage.Preparation featurePreparation = storage.cloneWorkspace(
                feature, root.resolve("workspace-feature"), "project-1");

        assertThat(featurePreparation.baselineKey()).isNotEqualTo(mainPreparation.baselineKey());
        assertThat(Files.readString(root.resolve("workspace-feature/app.ts"))).isEqualTo("feature");
    }

    @Test
    void releasesAnUnusedBaselineWithoutTouchingSiblingBaseline() throws IOException {
        Path source = root.resolve("source");
        Files.createDirectories(source);
        Files.writeString(source.resolve("README.md"), "readme");
        WorkspaceCopyOnWriteStorage storage = new WorkspaceCopyOnWriteStorage(root,
                (from, to) -> {
                    Files.copy(from, to);
                    return WorkspaceStorageMode.REFLINK;
                });
        WorkspaceCopyOnWriteStorage.Preparation preparation = storage.cloneWorkspace(
                source, root.resolve("workspace"), "project-1");

        storage.releaseBaseline(preparation.baseline(), false);

        assertThat(Files.exists(preparation.baseline())).isFalse();
        assertThat(Files.exists(root.resolve("workspace/README.md"))).isTrue();
    }

    @Test
    void rejectsUnsupportedCopyOnWriteInsteadOfCreatingAFullDuplicate() throws IOException {
        Path source = root.resolve("source");
        Files.createDirectories(source);
        Files.writeString(source.resolve("README.md"), "readme");
        WorkspaceCopyOnWriteStorage storage = new WorkspaceCopyOnWriteStorage(root,
                (from, to) -> {
                    Files.copy(from, to);
                    return WorkspaceStorageMode.COPY_FALLBACK;
                });

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> storage.cloneWorkspace(
                source, root.resolve("workspace"), "project-1"))
                .isInstanceOf(WorkspaceStorageException.class)
                .hasMessageContaining("Copy-on-Write");
        assertThat(Files.exists(root.resolve("workspace/README.md"))).isFalse();
    }
}
