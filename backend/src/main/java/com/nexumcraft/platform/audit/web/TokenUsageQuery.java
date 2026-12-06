package com.nexumcraft.platform.audit.web;

import java.time.LocalDate;
import java.util.UUID;

/** Token 用量排行榜查询参数。 */
public record TokenUsageQuery(
        TokenUsagePeriod period,
        LocalDate anchor,
        UUID projectId,
        UUID userId,
        UUID workspaceId,
        int page,
        int pageSize) {
}
