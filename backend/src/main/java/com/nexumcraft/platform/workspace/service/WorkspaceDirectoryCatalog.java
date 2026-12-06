package com.nexumcraft.platform.workspace.service;

import java.util.List;
import java.util.Optional;

/**
 * 工作区固定目录的单一策略注册表。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public final class WorkspaceDirectoryCatalog {
    /** 需求与资料目录。 */
    public static final String REFERENCES = "references";
    /** 阶段产物目录。 */
    public static final String ARTIFACTS = "artifacts";
    /** Git 项目代码目录。 */
    public static final String GIT = "git";
    /** 非受管辅助目录。 */
    public static final String OTHER = "other";
    private static final String ROOT_SEPARATOR = "/";
    private static final List<String> GIT_EXCLUDED_SEGMENTS = List.of(
            ".git", "target", "node_modules", "dist", "build", "coverage", ".cache");
    private static final List<WorkspaceDirectoryDefinition> DEFINITIONS = List.of(
            new WorkspaceDirectoryDefinition(
                    REFERENCES, "需求、资料、设计和接口输入",
                    "需求资料写入 references/raw、prd、openspec、design、api 或 assets",
                    true, true, true, List.of()),
            new WorkspaceDirectoryDefinition(
                    ARTIFACTS, "Agent 生成的阶段产物和交付物",
                    "阶段报告、交付文件和生成结果写入 artifacts",
                    true, true, true, List.of()),
            new WorkspaceDirectoryDefinition(
                    GIT, "项目代码工作树",
                    "业务代码和代码修改写入 git；生成物和依赖目录不得写入受管清单",
                    true, true, true, GIT_EXCLUDED_SEGMENTS),
            new WorkspaceDirectoryDefinition(
                    OTHER, "临时文件、辅助文件和无法归类的内容",
                    "无法归类的辅助内容写入 other；该目录不参与平台版本和恢复",
                    false, false, false, List.of()));

    /**
     * 返回所有固定目录定义。
     *
     * @return 不可修改的目录定义列表
     */
    public List<WorkspaceDirectoryDefinition> definitions() {
        return DEFINITIONS;
    }

    /**
     * 返回参与监控、版本和恢复的目录定义。
     *
     * @return 受管目录定义列表
     */
    public List<WorkspaceDirectoryDefinition> managedScopes() {
        return DEFINITIONS.stream().filter(WorkspaceDirectoryDefinition::managed).toList();
    }

    /**
     * 返回所有受管目录名，供版本、同步和恢复流程共享。
     *
     * @return 受管目录名
     */
    public List<String> managedScopeNames() {
        return managedScopes().stream().map(WorkspaceDirectoryDefinition::relativePath).toList();
    }

    /**
     * 判断顶层目录是否是平台受管 scope。
     *
     * @param scopeDir 顶层目录名
     * @return 是否受管
     */
    public boolean isManagedScope(String scopeDir) {
        return find(scopeDir).map(WorkspaceDirectoryDefinition::managed).orElse(false);
    }

    /**
     * 按顶层相对路径查找目录定义。
     *
     * @param relativePath 顶层相对路径
     * @return 匹配的目录定义
     */
    public Optional<WorkspaceDirectoryDefinition> find(String relativePath) {
        return DEFINITIONS.stream().filter(definition -> definition.relativePath().equals(relativePath))
                .findFirst();
    }

    /**
     * 判断工作区相对路径是否命中平台默认排除规则。
     *
     * @param relativePath 工作区相对路径
     * @return 是否应排除
     */
    public boolean isExcluded(String relativePath) {
        String normalized = normalize(relativePath);
        if (!normalized.startsWith(GIT + ROOT_SEPARATOR)) {
            return false;
        }
        String gitRelativePath = normalized.substring(GIT.length() + ROOT_SEPARATOR.length());
        List<String> excludedSegments = find(GIT)
                .map(WorkspaceDirectoryDefinition::excludedSegments)
                .orElse(List.of());
        return List.of(gitRelativePath.split(ROOT_SEPARATOR)).stream()
                .anyMatch(excludedSegments::contains);
    }

    /**
     * 判断工作区相对路径是否属于受管目录。
     *
     * @param relativePath 工作区相对路径
     * @return 是否由平台监控
     */
    public boolean isManaged(String relativePath) {
        String topLevel = normalize(relativePath).split(ROOT_SEPARATOR, 2)[0];
        return find(topLevel).map(WorkspaceDirectoryDefinition::managed).orElse(false)
                && !isExcluded(relativePath);
    }

    /**
     * 规范化用于策略判断的工作区相对路径。
     *
     * @param relativePath 工作区相对路径
     * @return 使用正斜杠且不带前导斜杠的路径
     */
    private String normalize(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            return "";
        }
        String normalized = relativePath.replace('\\', '/');
        if (normalized.startsWith("/")
                || List.of(normalized.split(ROOT_SEPARATOR)).contains("..")) {
            return "";
        }
        return normalized;
    }
}
