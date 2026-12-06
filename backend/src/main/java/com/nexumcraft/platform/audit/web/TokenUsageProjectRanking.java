package com.nexumcraft.platform.audit.web;

import java.util.UUID;

/** 项目维度的 Token 用量排行项。 */
public record TokenUsageProjectRanking(
        int rank,
        UUID projectId,
        String projectName,
        long promptTokens,
        long completionTokens,
        long contextTokens,
        long totalTokens,
        long modelCalls,
        long eventCount) {
}
