package com.nexumcraft.platform.workspace.web;

import com.nexumcraft.platform.workspace.domain.WorkspaceStatus;
import java.time.Instant;
import java.util.UUID;

/** 工作区灾备恢复结果。 */
public record WorkspaceRecoveryResponse(
        UUID workspaceId,
        String status,
        WorkspaceStatus workspaceStatus,
        int restoredScopeCount,
        int restoredFileCount,
        long restoredBytes,
        boolean retryable,
        Instant recoveredAt) {
}
