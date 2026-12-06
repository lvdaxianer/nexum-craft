package com.nexumcraft.platform.audit.domain;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;

/**
 * Nexum Runtime 发送的一次 run.usage 用量明细。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
@Entity
@Table(name = "token_usage_events", uniqueConstraints = @UniqueConstraint(
        name = "uk_token_usage_event", columnNames = {"platform_id", "event_id", "run_id"}))
public class TokenUsageEvent extends BasePlatformEntity {
    @Column(name = "event_id", nullable = false, length = 128)
    private String eventId;

    @Column(name = "run_id", nullable = false, length = 128)
    private String runId;

    @Column(name = "session_id", nullable = false, length = 128)
    private String sessionId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "project_id", nullable = false)
    private UUID projectId;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "model_calls", nullable = false)
    private int modelCalls;

    @Column(name = "prompt_tokens")
    private Long promptTokens;

    @Column(name = "completion_tokens")
    private Long completionTokens;

    @Column(name = "context_tokens")
    private Long contextTokens;

    @Column(name = "total_tokens")
    private Long totalTokens;

    protected TokenUsageEvent() {
    }

    /**
     * 创建一次平台范围内的 Token 用量明细。
     *
     * @param platformId 平台标识
     * @param eventId Hook 事件标识
     * @param runId Runtime 运行标识
     * @param sessionId Runtime 会话标识
     * @param userId 用户主键
     * @param projectId 项目主键
     * @param workspaceId 工作区主键
     * @param occurredAt Runtime 事件发生时间
     * @param modelCalls 模型调用次数
     * @param promptTokens 输入 Token 数
     * @param completionTokens 输出 Token 数
     * @param contextTokens 上下文 Token 估算数
     * @param totalTokens 输入和输出 Token 合计
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     */
    public TokenUsageEvent(
            String platformId,
            String eventId,
            String runId,
            String sessionId,
            UUID userId,
            UUID projectId,
            UUID workspaceId,
            Instant occurredAt,
            int modelCalls,
            Long promptTokens,
            Long completionTokens,
            Long contextTokens,
            Long totalTokens) {
        super(platformId);
        this.eventId = eventId;
        this.runId = runId;
        this.sessionId = sessionId;
        this.userId = userId;
        this.projectId = projectId;
        this.workspaceId = workspaceId;
        this.occurredAt = occurredAt;
        this.modelCalls = modelCalls;
        this.promptTokens = promptTokens;
        this.completionTokens = completionTokens;
        this.contextTokens = contextTokens;
        this.totalTokens = totalTokens;
    }

    public String getEventId() { return eventId; }
    public String getRunId() { return runId; }
    public String getSessionId() { return sessionId; }
    public UUID getUserId() { return userId; }
    public UUID getProjectId() { return projectId; }
    public UUID getWorkspaceId() { return workspaceId; }
    public Instant getOccurredAt() { return occurredAt; }
    public int getModelCalls() { return modelCalls; }
    public Long getPromptTokens() { return promptTokens; }
    public Long getCompletionTokens() { return completionTokens; }
    public Long getContextTokens() { return contextTokens; }
    public Long getTotalTokens() { return totalTokens; }
}
