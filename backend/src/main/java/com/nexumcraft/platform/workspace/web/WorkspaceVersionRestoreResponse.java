package com.nexumcraft.platform.workspace.web;

import java.time.Instant;
import java.util.UUID;

/**
 * 工作区版本恢复结果及覆盖风险摘要。
 *
 * @param restoredVersionId 被恢复的版本
 * @param scopeDir 受管目录
 * @param snapshotVersionId 恢复前自动保存的版本，可为空
 * @param overwrittenFileCount 被覆盖的文件数
 * @param overwrittenBytes 被覆盖的当前文件字节数
 * @param queuedChangeCount 已入队的同步变更数
 * @param checkpointScheduled 是否等待异步 checkpoint
 * @param restoredAt 恢复完成时间
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public record WorkspaceVersionRestoreResponse(
        UUID restoredVersionId,
        String scopeDir,
        UUID snapshotVersionId,
        int overwrittenFileCount,
        long overwrittenBytes,
        int queuedChangeCount,
        boolean checkpointScheduled,
        Instant restoredAt) {
}
