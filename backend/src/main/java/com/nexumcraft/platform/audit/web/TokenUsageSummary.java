package com.nexumcraft.platform.audit.web;

/** 一个统计窗口内的 Token 用量汇总。 */
public record TokenUsageSummary(
        long promptTokens,
        long completionTokens,
        long contextTokens,
        long totalTokens,
        long modelCalls,
        long eventCount) {
    public static TokenUsageSummary from(
            com.nexumcraft.platform.audit.repository.TokenUsageEventRepository.UsageAggregate aggregate) {
        if (aggregate == null) {
            return new TokenUsageSummary(0, 0, 0, 0, 0, 0);
        }
        return new TokenUsageSummary(
                value(aggregate.getPromptTokens()), value(aggregate.getCompletionTokens()),
                value(aggregate.getContextTokens()), value(aggregate.getTotalTokens()),
                value(aggregate.getModelCalls()), value(aggregate.getEventCount()));
    }

    private static long value(Long value) {
        return value == null ? 0 : value;
    }
}
