package com.nexumcraft.platform.workspace.web;

import java.util.UUID;

import com.nexumcraft.platform.workspace.domain.WorkspaceSnapshot;
import java.time.Instant;

/** 工作区快照公共响应。 */
public record WorkspaceSnapshotResponse(
        UUID id, UUID workspaceId, String name, Instant createdAt, String size) {
    public static WorkspaceSnapshotResponse from(WorkspaceSnapshot snapshot) {
        return new WorkspaceSnapshotResponse(
                snapshot.getId(), snapshot.getWorkspaceId(), snapshot.getName(),
                snapshot.getCreatedAt(), formatSize(snapshot.getSizeBytes()));
    }

    private static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return (bytes / 1024) + " KB";
        return (bytes / (1024 * 1024)) + " MB";
    }
}
