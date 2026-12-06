package com.nexumcraft.platform.audit.web;

import com.nexumcraft.platform.common.api.PageResponse;
import java.time.Instant;

/** Token 排行榜查询响应。 */
public record TokenUsageAuditResponse(
        TokenUsagePeriod period,
        String timezone,
        Instant from,
        Instant to,
        TokenUsageSummary currentUser,
        PageResponse<TokenUsageProjectRanking> projects) {
}
