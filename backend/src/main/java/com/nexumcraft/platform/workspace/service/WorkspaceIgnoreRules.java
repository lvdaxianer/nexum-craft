package com.nexumcraft.platform.workspace.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * 统一应用 Git 工作树默认排除规则和项目 .gitignore 规则。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public final class WorkspaceIgnoreRules {
    private final WorkspaceDirectoryCatalog catalog;

    /** 使用默认工作区目录策略创建忽略规则。 */
    public WorkspaceIgnoreRules() {
        this(new WorkspaceDirectoryCatalog());
    }

    /**
     * 使用指定目录策略创建忽略规则。
     *
     * @param catalog 工作区目录策略
     */
    public WorkspaceIgnoreRules(WorkspaceDirectoryCatalog catalog) {
        this.catalog = catalog;
    }

    /**
     * 判断 Git 工作树中的候选路径是否被平台或项目忽略。
     *
     * @param gitRoot Git 工作树根目录
     * @param candidate 候选文件或目录
     * @return 是否排除
     */
    public boolean isExcluded(Path gitRoot, Path candidate) {
        return isExcluded(gitRoot, candidate, readGitignore(gitRoot));
    }

    /**
     * 使用已加载的 .gitignore 规则判断候选路径，避免扫描每个文件时重复读取配置。
     *
     * @param gitRoot Git 工作树根目录
     * @param candidate 候选文件或目录
     * @param gitignoreRules 已加载的项目忽略规则
     * @return 是否排除
     */
    public boolean isExcluded(Path gitRoot, Path candidate, List<String> gitignoreRules) {
        if (gitRoot == null || candidate == null) {
            return true;
        }
        Path normalizedRoot = gitRoot.toAbsolutePath().normalize();
        Path normalizedCandidate = candidate.toAbsolutePath().normalize();
        if (!normalizedCandidate.startsWith(normalizedRoot)
                || normalizedCandidate.equals(normalizedRoot)) {
            return true;
        }
        String relative = normalizedRoot.relativize(normalizedCandidate).toString()
                .replace(normalizedCandidate.getFileSystem().getSeparator(), "/");
        if (catalog.isExcluded(WorkspaceDirectoryCatalog.GIT + "/" + relative)) {
            return true;
        }
        return gitignoreRules.stream().anyMatch(pattern -> matches(pattern, relative));
    }

    /**
     * 读取 Git 工作树的 .gitignore 规则。
     *
     * @param gitRoot Git 工作树根目录
     * @return 忽略规则
     */
    public List<String> loadGitignore(Path gitRoot) {
        return readGitignore(gitRoot);
    }

    private List<String> readGitignore(Path gitRoot) {
        Path gitignore = gitRoot.resolve(".gitignore").normalize();
        if (!Files.isRegularFile(gitignore)) {
            return List.of();
        }
        try {
            return Files.readAllLines(gitignore).stream()
                    .map(String::trim)
                    .filter(line -> !line.isBlank() && !line.startsWith("#") && !line.startsWith("!"))
                    .toList();
        } catch (IOException exception) {
            return List.of();
        }
    }

    private boolean matches(String rawPattern, String relative) {
        String pattern = rawPattern.trim();
        boolean directoryPattern = pattern.endsWith("/");
        pattern = trimSlashes(pattern);
        if (pattern.isBlank()) {
            return false;
        }
        String normalizedPattern = pattern;
        if (!pattern.contains("/")) {
            return relativeSegments(relative).stream()
                    .anyMatch(segment -> matchesGlob(normalizedPattern, segment));
        }
        String candidate = relative;
        if (directoryPattern && !candidate.equals(pattern) && !candidate.startsWith(pattern + "/")) {
            return false;
        }
        return matchesGlob(pattern, candidate)
                || candidate.contains("/" + pattern + "/")
                || candidate.endsWith("/" + pattern);
    }

    private List<String> relativeSegments(String relative) {
        return List.of(relative.split("/"));
    }

    private boolean matchesGlob(String pattern, String candidate) {
        try {
            return Path.of(candidate).getFileSystem().getPathMatcher("glob:" + pattern).matches(Path.of(candidate));
        } catch (RuntimeException exception) {
            return pattern.equals(candidate);
        }
    }

    private String trimSlashes(String pattern) {
        return pattern.replaceFirst("^/+", "").replaceFirst("/+$", "");
    }
}
