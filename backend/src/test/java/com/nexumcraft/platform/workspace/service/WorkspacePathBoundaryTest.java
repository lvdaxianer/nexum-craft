package com.nexumcraft.platform.workspace.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class WorkspacePathBoundaryTest {
    @Test
    void rejectsBlankRootBeforeAnyResourceIsCreated() {
        assertThrows(WorkspaceException.class, () -> new WorkspacePathBoundary("  "));
    }

    @Test
    void derivesProjectWorkspaceAndResourceDirectoriesUnderTheConfiguredRoot() {
        WorkspacePathBoundary boundary = new WorkspacePathBoundary("/data/nexum");

        assertEquals(
                Path.of("/data/nexum/uu/01"),
                boundary.workspaceDirectory("uu", "01"));
        assertEquals(
                Path.of("/data/nexum/uu/01/references"),
                boundary.referencesDirectory("uu", "01"));
        assertEquals(
                Path.of("/data/nexum/uu/01/git"),
                boundary.gitDirectory("uu", "01"));
        assertEquals(
                Path.of("/data/nexum/uu/01/artifacts"),
                boundary.artifactsDirectory("uu", "01"));
    }

    @Test
    void rejectsIdentifiersThatEscapeTheRoot() {
        WorkspacePathBoundary boundary = new WorkspacePathBoundary("/data/nexum");

        assertThrows(
                WorkspaceException.class,
                () -> boundary.workspaceDirectory("../outside", "01"));
    }
}
