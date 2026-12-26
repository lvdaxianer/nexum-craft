package com.nexumcraft.platform.session.monitor;

import java.time.Instant;
import java.util.Objects;

/**
 * 单次读取 Runtime Session state 后的规范化快照。
 *
 * @param sessionStatus Runtime 会话状态原始值
 * @param pendingPermissionCount 待审批请求数
 * @param pendingQuestionCount 待回答提问数
 * @param permissionSummary 首个待审批安全摘要
 * @param questionSummary 首个待提问安全摘要
 * @param goalProgress 活动目标进展文本
 * @param taskStatus 当前任务计时状态
 * @param taskStartedAt 当前任务开始时间（无活动任务时为空）
 * @param lastSequence 已观察事件序号
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
public record RuntimeMonitorSnapshot(
        String sessionStatus,
        int pendingPermissionCount,
        int pendingQuestionCount,
        String permissionSummary,
        String questionSummary,
        String goalProgress,
        String taskStatus,
        Instant taskStartedAt,
        long lastSequence) {
    /**
     * 规范化字符串字段非空与数值下界。
     *
     * @param sessionStatus 会话状态
     * @param pendingPermissionCount 待审批数
     * @param pendingQuestionCount 待提问数
     * @param permissionSummary 审批摘要
     * @param questionSummary 提问摘要
     * @param goalProgress 目标进展
     * @param taskStatus 任务状态
     * @param taskStartedAt 任务开始时间
     * @param lastSequence 事件序号
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public RuntimeMonitorSnapshot {
        sessionStatus = Objects.requireNonNullElse(sessionStatus, "idle");
        permissionSummary = Objects.requireNonNullElse(permissionSummary, "");
        questionSummary = Objects.requireNonNullElse(questionSummary, "");
        goalProgress = Objects.requireNonNullElse(goalProgress, "");
        taskStatus = Objects.requireNonNullElse(taskStatus, "");
        pendingPermissionCount = Math.max(0, pendingPermissionCount);
        pendingQuestionCount = Math.max(0, pendingQuestionCount);
        lastSequence = Math.max(0L, lastSequence);
    }

    /**
     * 返回全部待人工处理请求数量。
     *
     * @return 待审批与待提问总数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public int pendingCount() {
        return pendingPermissionCount + pendingQuestionCount;
    }

    /**
     * 判断会话或当前任务是否处于运行中。
     *
     * @return 会话或任务状态为 running 时返回 true
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public boolean isRunningState() {
        return SessionMonitorConstants.RUNTIME_STATUS_RUNNING.equals(sessionStatus)
                || SessionMonitorConstants.RUNTIME_STATUS_RUNNING.equals(taskStatus);
    }
}
