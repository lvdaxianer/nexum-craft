package com.nexumcraft.platform.workspace.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlatformRootServiceTest {
    @TempDir
    Path tempRoot;

    @Test
    void preparesAndReportsAUsableRoot() {
        PlatformRootService service = new PlatformRootService(tempRoot.toString());

        assertEquals(tempRoot.toAbsolutePath().normalize(), service.ensureUsable());
        assertTrue(Files.isDirectory(tempRoot));
        assertTrue(Files.isDirectory(tempRoot.resolve("_platform/tmp")));
        assertTrue(Files.isDirectory(tempRoot.resolve("_platform/trash")));
        assertTrue(Files.isDirectory(tempRoot.resolve("_platform/locks")));
    }
}
