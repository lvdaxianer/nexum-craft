package com.nexumcraft.platform.audit.domain;

import java.util.Locale;
import java.util.Map;

/**
 * 审计动作和对象类型的后端中文语义目录。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-16
 */
public final class AuditLabelCatalog {
    private static final String UNKNOWN_ACTION = "其他操作";
    private static final String UNKNOWN_TARGET = "其他对象";
    private static final Map<String, String> ACTION_LABELS = Map.ofEntries(
            Map.entry("LOGIN", "登录"),
            Map.entry("SESSION_REFRESHED", "刷新登录会话"),
            Map.entry("LOGOUT", "退出登录"),
            Map.entry("SESSION_INVALID", "会话失效"),
            Map.entry("WORKSPACE_CREATED", "创建工作区"),
            Map.entry("WORKSPACE_RENAMED", "重命名工作区"),
            Map.entry("WORKSPACE_CLONED", "克隆工作区"),
            Map.entry("WORKSPACE_TERMINAL_EXEC", "执行工作区终端命令"),
            Map.entry("SKILL_REFERENCED", "引用技能"),
            Map.entry("MCP_AUTHORIZED", "授权 MCP"),
            Map.entry("PLATFORM_SETTINGS_UPDATED", "修改平台设置"),
            Map.entry("PROJECT_CREATED", "创建项目"),
            Map.entry("PROJECT_UPDATED", "修改项目"),
            Map.entry("PROJECT_DELETED", "删除项目"),
            Map.entry("ORGANIZATION_CREATED", "创建组织"),
            Map.entry("ORGANIZATION_UPDATED", "修改组织"),
            Map.entry("ORGANIZATION_DELETED", "删除组织"),
            Map.entry("MODEL_CREATED", "创建模型"),
            Map.entry("MODEL_UPDATED", "修改模型"),
            Map.entry("MODEL_DELETED", "删除模型"),
            Map.entry("PROMPT_CREATED", "创建提示词"),
            Map.entry("PROMPT_UPDATED", "修改提示词"),
            Map.entry("PROMPT_DELETED", "删除提示词"),
            Map.entry("SCENARIO_CREATED", "创建场景模板"),
            Map.entry("SCENARIO_UPDATED", "修改场景模板"),
            Map.entry("SCENARIO_DELETED", "删除场景模板"));
    private static final Map<String, String> TARGET_LABELS = Map.ofEntries(
            Map.entry("ACCOUNT", "账号"),
            Map.entry("SESSION", "登录会话"),
            Map.entry("WORKSPACE", "工作区"),
            Map.entry("PROJECT", "项目"),
            Map.entry("ORGANIZATION", "组织"),
            Map.entry("USER", "用户"),
            Map.entry("ROLE", "角色"),
            Map.entry("DEPARTMENT", "部门"),
            Map.entry("SKILL", "技能"),
            Map.entry("MCP", "MCP 服务"),
            Map.entry("MODEL", "模型"),
            Map.entry("PROMPT", "提示词"),
            Map.entry("SCENARIO", "场景模板"),
            Map.entry("PLATFORM", "平台"),
            Map.entry("DELIVERY", "交付"));

    /**
     * 禁止创建目录实例。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-16
     */
    private AuditLabelCatalog() {
    }

    /**
     * 解析动作中文名称，优先使用事件自身的中文快照。
     *
     * @param action 动作编码
     * @param preferredLabel 事件提供的中文名称
     * @return 可展示的中文动作名称
     * @author lvdaxianer@yeah.net
     * @date 2026-12-16
     */
    public static String actionLabel(String action, String preferredLabel) {
        if (preferredLabel != null && !preferredLabel.isBlank()) {
            return preferredLabel.trim();
        }
        return ACTION_LABELS.getOrDefault(normalize(action), UNKNOWN_ACTION);
    }

    /**
     * 解析对象类型中文名称，优先使用事件自身的中文快照。
     *
     * @param targetType 对象类型编码
     * @param preferredLabel 事件提供的中文名称
     * @return 可展示的中文对象名称
     * @author lvdaxianer@yeah.net
     * @date 2026-12-16
     */
    public static String targetLabel(String targetType, String preferredLabel) {
        if (preferredLabel != null && !preferredLabel.isBlank()) {
            return preferredLabel.trim();
        }
        return TARGET_LABELS.getOrDefault(normalize(targetType), UNKNOWN_TARGET);
    }

    /**
     * 归一化目录键。
     *
     * @param value 原始编码
     * @return 大写编码或空字符串
     * @author lvdaxianer@yeah.net
     * @date 2026-12-16
     */
    private static String normalize(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }
}
