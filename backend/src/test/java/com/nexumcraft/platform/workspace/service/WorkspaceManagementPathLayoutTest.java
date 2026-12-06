package com.nexumcraft.platform.workspace.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorkspaceManagementPathLayoutTest {
    @TempDir
    Path root;

    @Test
    void derivesProjectWorkspaceReferencesAndOptionalGitUnderPlatformRoot() throws Exception {
        WorkspacePathBoundary boundary = new WorkspacePathBoundary(root.toString());
        Path workspace = boundary.workspaceDirectory("uu", "id01");
        Files.createDirectories(boundary.referencesDirectory("uu", "id01"));
        Files.createDirectories(boundary.artifactsDirectory("uu", "id01"));
        Files.createDirectories(boundary.gitDirectory("uu", "id01"));
        Files.createDirectories(boundary.otherDirectory("uu", "id01"));

        assertEquals(root.resolve("uu").resolve("id01"), workspace);
        assertTrue(Files.isDirectory(workspace.resolve("references")));
        assertTrue(Files.isDirectory(workspace.resolve("artifacts")));
        assertTrue(Files.isDirectory(workspace.resolve("git")));
        assertTrue(Files.isDirectory(workspace.resolve("other")));
    }
}
