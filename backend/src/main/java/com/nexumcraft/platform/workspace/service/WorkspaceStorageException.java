package com.nexumcraft.platform.workspace.service;

/** 工作区共享存储或写时复制失败。 */
public class WorkspaceStorageException extends RuntimeException {
    public WorkspaceStorageException(String message) {
        super(message);
    }

    public WorkspaceStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
