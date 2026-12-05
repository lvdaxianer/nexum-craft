package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** 负责校验和准备平台级存储根目录。 */
public final class PlatformRootService {
    private final Path root;

    public PlatformRootService(String configuredRoot) {
        if (configuredRoot == null || configuredRoot.isBlank()) {
            throw new WorkspaceException(ApiErrorCode.ROOT_INVALID);
        }
        try {
            root = Path.of(configuredRoot).toAbsolutePath().normalize();
        } catch (RuntimeException exception) {
            throw new WorkspaceException(ApiErrorCode.ROOT_INVALID);
        }
    }

    public Path ensureUsable() {
        try {
            Files.createDirectories(root);
            Files.createDirectories(root.resolve("_platform").resolve("tmp"));
            Files.createDirectories(root.resolve("_platform").resolve("trash"));
            Files.createDirectories(root.resolve("_platform").resolve("locks"));
        } catch (IOException | SecurityException exception) {
            throw new WorkspaceException(ApiErrorCode.ROOT_UNAVAILABLE);
        }
        if (!Files.isDirectory(root) || !Files.isWritable(root)) {
            throw new WorkspaceException(ApiErrorCode.ROOT_UNAVAILABLE);
        }
        return root;
    }
}
