package com.nexumcraft.platform.session.monitor;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * 将 Runtime 快照映射为监控状态与进展文本的策略表（替代多重相等 if 分支）。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
public final class SessionMonitorStatusResolver {
    /** 有序状态判定规则：优先级从上到下依次匹配。 */
    private static final List<StatusRule> STATUS_RULES = List.of(
            new StatusRule(s -> s.pendingPermissionCount() > 0, SessionMonitorStatus.WAITING_APPROVAL),
            new StatusRule(s -> s.pendingQuestionCount() > 0, SessionMonitorStatus.WAITING_QUESTION),
            new StatusRule(RuntimeMonitorSnapshot::isRunningState, SessionMonitorStatus.RUNNING),
            new StatusRule(s -> isRuntime(s, SessionMonitorConstants.RUNTIME_STATUS_FAILED),
                    SessionMonitorStatus.FAILED),
            new StatusRule(s -> isRuntime(s, SessionMonitorConstants.RUNTIME_STATUS_COMPLETED),
                    SessionMonitorStatus.COMPLETED),
            new StatusRule(s -> isRuntime(s, SessionMonitorConstants.RUNTIME_STATUS_CANCELLED),
                    SessionMonitorStatus.CANCELLED));

    /** 无特化摘要时的默认状态文案映射。 */
    private static final Map<SessionMonitorStatus, String> DEFAULT_PROGRESS;

    static {
        EnumMap<SessionMonitorStatus, String> defaults = new EnumMap<>(SessionMonitorStatus.class);
        defaults.put(SessionMonitorStatus.WAITING_APPROVAL, SessionMonitorConstants.PROGRESS_APPROVAL_DEFAULT);
        defaults.put(SessionMonitorStatus.WAITING_QUESTION, SessionMonitorConstants.PROGRESS_QUESTION_DEFAULT);
        defaults.put(SessionMonitorStatus.RUNNING, SessionMonitorConstants.PROGRESS_RUNNING_DEFAULT);
        defaults.put(SessionMonitorStatus.FAILED, SessionMonitorConstants.PROGRESS_FAILED_DEFAULT);
        defaults.put(SessionMonitorStatus.COMPLETED, SessionMonitorConstants.PROGRESS_COMPLETED_DEFAULT);
        defaults.put(SessionMonitorStatus.CANCELLED, SessionMonitorConstants.PROGRESS_CANCELLED_DEFAULT);
        defaults.put(SessionMonitorStatus.IDLE, SessionMonitorConstants.PROGRESS_IDLE_DEFAULT);
        DEFAULT_PROGRESS = Map.copyOf(defaults);
    }

    /**
     * 常量工具类禁止实例化。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private SessionMonitorStatusResolver() {
    }

    /**
     * 解析快照对应的监控展示状态。
     *
     * @param snapshot Runtime 状态快照
     * @return 监控状态枚举
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public static SessionMonitorStatus resolveStatus(RuntimeMonitorSnapshot snapshot) {
        return STATUS_RULES.stream()
                .filter(rule -> rule.predicate().test(snapshot))
                .map(StatusRule::status)
                .findFirst()
                .orElse(SessionMonitorStatus.IDLE);
    }

    /**
     * 解析面向小卡片的一行真实进展文本（最长不超过常量上限）。
     *
     * @param snapshot Runtime 状态快照
     * @param status 已解析的监控状态
     * @return 截断后的非空进展文本
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public static String resolveProgressText(RuntimeMonitorSnapshot snapshot, SessionMonitorStatus status) {
        String specific = specificSummary(snapshot, status);
        String chosen = Stream.of(specific, snapshot.goalProgress(), DEFAULT_PROGRESS.get(status))
                .filter(text -> text != null && !text.isBlank())
                .findFirst()
                .orElse(SessionMonitorConstants.PROGRESS_IDLE_DEFAULT);
        return abbreviate(chosen.trim(), SessionMonitorConstants.PROGRESS_TEXT_MAX_LENGTH);
    }

    /**
     * 按状态选择特化摘要文本。
     *
     * @param snapshot 状态快照
     * @param status 监控状态
     * @return 对应摘要（无则空字符串）
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private static String specificSummary(RuntimeMonitorSnapshot snapshot, SessionMonitorStatus status) {
        return switch (status) {
            case WAITING_APPROVAL -> snapshot.permissionSummary();
            case WAITING_QUESTION -> snapshot.questionSummary();
            default -> "";
        };
    }

    /**
     * 比较 Runtime 会话原始状态字符串。
     *
     * @param snapshot 状态快照
     * @param expected 目标状态
     * @return 是否相等
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private static boolean isRuntime(RuntimeMonitorSnapshot snapshot, String expected) {
        return expected.equals(snapshot.sessionStatus());
    }

    /**
     * 截断超长文本且不影响短文本。
     *
     * @param text 输入文本
     * @param maxLength 最大字符数
     * @return 截断后文本
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public static String abbreviate(String text, int maxLength) {
        return text.length() <= maxLength ? text : text.substring(0, maxLength);
    }

    /**
     * 单条状态策略记录。
     *
     * @param predicate 命中条件
     * @param status 命中后的状态
     */
    private record StatusRule(Predicate<RuntimeMonitorSnapshot> predicate, SessionMonitorStatus status) {
    }
}
