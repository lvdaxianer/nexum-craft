package com.nexumcraft.platform.workspace.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorkspaceRuntimeIsolationServiceTest {
    @TempDir
    Path temp;

    private final WorkspaceFileChangeMonitor monitor = new WorkspaceFileChangeMonitor();
    private final WorkspaceRuntimeIsolationService service = new WorkspaceRuntimeIsolationService(monitor);

    @AfterEach
    void closeMonitor() {
        monitor.close();
    }

    @Test
    void preparesIndependentRuntimeDirectoriesPortsAndEnvironment() throws Exception {
        Path firstRoot = Files.createDirectory(temp.resolve("workspace-a"));
        Path secondRoot = Files.createDirectory(temp.resolve("workspace-b"));
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        WorkspaceRuntimeIsolationService.RuntimeContext firstContext = service.prepare(first, firstRoot);
        WorkspaceRuntimeIsolationService.RuntimeContext secondContext = service.prepare(second, secondRoot);

        assertThat(firstContext.buildDirectory()).isNotEqualTo(secondContext.buildDirectory());
        assertThat(firstContext.port()).isNotEqualTo(secondContext.port());
        assertThat(firstContext.environment().get("NEXUM_WORKSPACE_ID")).isEqualTo(first.toString());
        assertThat(firstContext.environment().get("NEXUM_WORKSPACE_BUILD_DIR"))
                .isEqualTo(firstContext.buildDirectory().toString());
        assertThat(Files.isDirectory(firstContext.dependencyDirectory())).isTrue();
        assertThat(Files.isDirectory(secondContext.logDirectory())).isTrue();
    }

    @Test
    void fileChangesAreReportedOnlyForTheWorkspaceThatChanged() throws Exception {
        Path firstRoot = Files.createDirectory(temp.resolve("workspace-a"));
        Path secondRoot = Files.createDirectory(temp.resolve("workspace-b"));
        Files.createDirectories(firstRoot.resolve("src"));
        Files.createDirectories(secondRoot.resolve("src"));
        Files.writeString(firstRoot.resolve("src/App.vue"), "A");
        Files.writeString(secondRoot.resolve("src/App.vue"), "A");
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        service.scanFileChanges(first, firstRoot);
        service.scanFileChanges(second, secondRoot);

        Files.writeString(firstRoot.resolve("src/App.vue"), "A changed");

        List<WorkspaceFileChangeMonitor.FileChange> firstChanges = service.scanFileChanges(first, firstRoot);
        List<WorkspaceFileChangeMonitor.FileChange> secondChanges = service.scanFileChanges(second, secondRoot);

        assertThat(firstChanges).extracting(WorkspaceFileChangeMonitor.FileChange::workspaceId)
                .containsOnly(first);
        assertThat(firstChanges).extracting(WorkspaceFileChangeMonitor.FileChange::path)
                .containsExactly("src/App.vue");
        assertThat(firstChanges).extracting(WorkspaceFileChangeMonitor.FileChange::type)
                .containsExactly(WorkspaceFileChangeMonitor.ChangeType.MODIFIED);
        assertThat(secondChanges).isEmpty();
    }

    @Test
    void atomicRenameIsReportedAsOneWorkspaceRename() throws Exception {
        Path root = Files.createDirectory(temp.resolve("workspace"));
        Files.writeString(root.resolve("old.vue"), "same content");
        UUID workspace = UUID.randomUUID();
        service.scanFileChanges(workspace, root);
        Files.move(root.resolve("old.vue"), root.resolve("new.vue"));

        assertThat(service.scanFileChanges(workspace, root))
                .extracting(WorkspaceFileChangeMonitor.FileChange::path,
                        WorkspaceFileChangeMonitor.FileChange::type)
                .containsExactly(org.assertj.core.groups.Tuple.tuple(
                        "new.vue", WorkspaceFileChangeMonitor.ChangeType.RENAMED));
    }

    @Test
    void cleanupStopsOnlyTheTargetWorkspaceProcesses() throws Exception {
        Path firstRoot = Files.createDirectory(temp.resolve("workspace-a"));
        Path secondRoot = Files.createDirectory(temp.resolve("workspace-b"));
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        service.prepare(first, firstRoot);
        service.prepare(second, secondRoot);
        Process firstProcess = new ProcessBuilder("sleep", "30").start();
        Process secondProcess = new ProcessBuilder("sleep", "30").start();
        service.registerProcess(first, firstProcess);
        service.registerProcess(second, secondProcess);
        try {
            service.cleanup(first);
            assertThat(firstProcess.waitFor(2, TimeUnit.SECONDS)).isTrue();
            assertThat(secondProcess.isAlive()).isTrue();
        } finally {
            service.cleanup(second);
        }
    }

    @Test
    void preparingAWorkspaceStartsOnlyItsOwnFileChangeQueue() throws Exception {
        Path firstRoot = Files.createDirectory(temp.resolve("workspace-a"));
        Path secondRoot = Files.createDirectory(temp.resolve("workspace-b"));
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        service.prepare(first, firstRoot);
        service.prepare(second, secondRoot);

        Files.createDirectories(firstRoot.resolve("src"));
        Files.writeString(firstRoot.resolve("src/App.vue"), "AI change");
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        List<WorkspaceFileChangeMonitor.FileChange> firstChanges;
        do {
            firstChanges = service.drainFileChanges(first);
            if (firstChanges.isEmpty()) Thread.sleep(50);
        } while (firstChanges.isEmpty() && System.nanoTime() < deadline);

        assertThat(firstChanges).extracting(WorkspaceFileChangeMonitor.FileChange::workspaceId)
                .containsOnly(first);
        assertThat(firstChanges).extracting(WorkspaceFileChangeMonitor.FileChange::path)
                .contains("src/App.vue");
        assertThat(service.drainFileChanges(second)).isEmpty();
    }
}
