package com.nexumcraft.platform.organization.security;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 当前平台的叶子菜单权限目录。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
public final class MenuPermissionCatalog {
    public static final String DASHBOARD = "menu:dashboard";
    public static final String PROJECTS = "menu:projects";
    public static final String SESSIONS = "menu:sessions";
    public static final String DEPARTMENTS = "menu:organization:departments";
    public static final String USERS = "menu:organization:users";
    public static final String ROLES = "menu:organization:roles";
    public static final String SKILLS = "menu:marketplace:skill";
    public static final String MCP = "menu:marketplace:mcp";
    public static final String MODELS = "menu:marketplace:model";
    public static final String PROMPTS = "menu:marketplace:prompt";
    public static final String SCENARIO_TEMPLATES = "menu:marketplace:scenario-template";
    public static final String AUDIT_LOGS = "menu:audit:logs";
    public static final String TOKEN_USAGE = "menu:audit:token-usage";
    public static final String SETTINGS = "menu:settings";

    private static final List<MenuPermissionDefinition> LEAF_MENUS = List.of(
            new MenuPermissionDefinition(DASHBOARD, "工作台", "/", "platform", "工作空间"),
            new MenuPermissionDefinition(PROJECTS, "项目", "/projects", "platform", "工作空间"),
            new MenuPermissionDefinition(SESSIONS, "会话", "/sessions", "platform", "工作空间"),
            new MenuPermissionDefinition(DEPARTMENTS, "部门架构", "/organization/departments", "organization", "组织管理"),
            new MenuPermissionDefinition(USERS, "人员管理", "/organization/users", "organization", "组织管理"),
            new MenuPermissionDefinition(ROLES, "角色管理", "/organization/roles", "organization", "组织管理"),
            new MenuPermissionDefinition(SKILLS, "Skill 广场", "/marketplace/skill", "marketplace", "资源广场"),
            new MenuPermissionDefinition(MCP, "MCP 广场", "/marketplace/mcp", "marketplace", "资源广场"),
            new MenuPermissionDefinition(MODELS, "模型广场", "/marketplace/model", "marketplace", "资源广场"),
            new MenuPermissionDefinition(PROMPTS, "Prompt 广场", "/marketplace/prompt", "marketplace", "资源广场"),
            new MenuPermissionDefinition(SCENARIO_TEMPLATES, "场景模板", "/marketplace/scenario-template", "marketplace", "资源广场"),
            new MenuPermissionDefinition(AUDIT_LOGS, "操作记录", "/audit", "audit", "审计记录"),
            new MenuPermissionDefinition(TOKEN_USAGE, "Token 排行榜", "/audit/token-usage", "audit", "审计记录"),
            new MenuPermissionDefinition(SETTINGS, "平台设置", "/settings", "root", "独立入口"));

    /**
     * 禁止实例化菜单权限目录。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    private MenuPermissionCatalog() {
    }

    /**
     * 返回只读的叶子菜单目录。
     *
     * @return 叶子菜单目录
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    public static List<MenuPermissionDefinition> definitions() {
        return LEAF_MENUS;
    }

    /**
     * 返回全部叶子菜单权限编码。
     *
     * @return 菜单权限编码集合
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    public static Set<String> codes() {
        return LEAF_MENUS.stream()
                .map(MenuPermissionDefinition::code)
                .collect(Collectors.toUnmodifiableSet());
    }
}
