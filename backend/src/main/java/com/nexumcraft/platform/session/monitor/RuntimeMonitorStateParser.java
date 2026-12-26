package com.nexumcraft.platform.session.monitor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Optional;

/**
 * 将 Runtime /state 的 JSON envelope 解析为规范化不可变快照（纯内存解析，无远程调用）。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
public final class RuntimeMonitorStateParser {
    private final ObjectMapper objectMapper;

    /**
     * 创建绑定 Jackson 解析器的解析实例。
     *
     * @param objectMapper JSON 对象映射器
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public RuntimeMonitorStateParser(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * 解析 state envelope 并校验 data 对象存在。
     *
     * @param body HTTP 响应体字符串
     * @return 规范化快照
     * @throws IOException 当 JSON 格式错误或缺少 data 对象时抛出
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public RuntimeMonitorSnapshot parse(String body) throws IOException {
        JsonNode root = objectMapper.readTree(body);
        JsonNode data = root == null ? null : root.path("data");
        if (data == null || !data.isObject()) {
            throw new IOException("runtime state envelope missing data object");
        }
        JsonNode task = data.path("task");
        return new RuntimeMonitorSnapshot(
                data.path("session").path("status").asText("idle"),
                arraySize(data.path("pendingPermissions")),
                arraySize(data.path("pendingQuestions")),
                permissionSummary(data.path("pendingPermissions")),
                questionSummary(data.path("pendingQuestions")),
                activeGoalProgress(data.path("goals")),
                task.path("status").asText(""),
                parseInstant(task.path("taskStartedAt").asText("")).orElse(null),
                data.path("lastSequence").asLong(0L));
    }

    /**
     * 读取 JSON 数组节点长度。
     *
     * @param node JSON 节点
     * @return 数组长度（非数组返回 0）
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private int arraySize(JsonNode node) {
        return node != null && node.isArray() ? node.size() : 0;
    }

    /**
     * 提取首个待审批请求的动作与资源摘要并限长。
     *
     * @param permissions 待审批数组节点
     * @return 限长后的审批摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private String permissionSummary(JsonNode permissions) {
        if (permissions == null || !permissions.isArray() || permissions.isEmpty()) {
            return "";
        }
        JsonNode first = permissions.get(0);
        String action = first.path("action").asText("").trim();
        String resource = first.path("resource").asText("").trim();
        String combined = resource.isEmpty() ? action : (action + " " + resource).trim();
        return SessionMonitorStatusResolver.abbreviate(combined, SessionMonitorConstants.PROGRESS_TEXT_MAX_LENGTH);
    }

    /**
     * 提取首个待回答问题的文本或标题摘要并限长。
     *
     * @param questions 待提问数组节点
     * @return 限长后的提问摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private String questionSummary(JsonNode questions) {
        if (questions == null || !questions.isArray() || questions.isEmpty()) {
            return "";
        }
        JsonNode first = questions.get(0);
        String question = first.path("question").asText("").trim();
        String text = question.isEmpty() ? first.path("header").asText("").trim() : question;
        return SessionMonitorStatusResolver.abbreviate(text, SessionMonitorConstants.PROGRESS_TEXT_MAX_LENGTH);
    }

    /**
     * 查找活动 Goal 的首条非空进展文本。
     *
     * @param goals Goal 数组节点
     * @return 活动 Goal 进展文本（无则空字符串）
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private String activeGoalProgress(JsonNode goals) {
        if (goals == null || !goals.isArray()) {
            return "";
        }
        for (JsonNode goal : goals) {
            if (isActiveGoalWithProgress(goal)) {
                return SessionMonitorStatusResolver.abbreviate(
                        goal.path("progress").asText("").trim(),
                        SessionMonitorConstants.PROGRESS_TEXT_MAX_LENGTH);
            }
        }
        return "";
    }

    /**
     * 判断 Goal 是否激活且带有非空进展说明。
     *
     * @param goal 单个 Goal 节点
     * @return 满足条件返回 true
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private boolean isActiveGoalWithProgress(JsonNode goal) {
        if (!SessionMonitorConstants.GOAL_STATUS_ACTIVE.equals(goal.path("status").asText())) {
            return false;
        }
        return !goal.path("progress").asText("").trim().isEmpty();
    }

    /**
     * 解析 ISO 时间字符串为 Optional 防止返回 null。
     *
     * @param value ISO 时间字符串
     * @return 解析出的 Instant 或空 Optional
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private Optional<Instant> parseInstant(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Instant.parse(value));
        } catch (DateTimeParseException exception) {
            return Optional.empty();
        }
    }
}
