package com.nexumcraft.platform.session.web;

import java.util.List;
import java.util.UUID;

/**
 * 快速会话批量动作结果。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
public record BatchSessionActionResponse(
        String action,
        int requestedCount,
        List<UUID> successIds,
        List<BatchSessionActionFailure> failed) {
    /**
     * 规范化批量动作集合，避免响应携带可变列表。
     */
    public BatchSessionActionResponse {
        successIds = successIds == null ? List.of() : List.copyOf(successIds);
        failed = failed == null ? List.of() : List.copyOf(failed);
    }
}
