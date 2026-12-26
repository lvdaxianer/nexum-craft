package com.nexumcraft.platform.workspace.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

/**
 * 从独立 TXT 模板渲染工作区会话的内置提示词。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
@Service
public class WorkspaceSessionPromptRenderer {
    private static final String TEMPLATE_RESOURCE = "prompts/workspace-session-system.txt";
    private static final String PROJECT_PROMPT_DELIMITER =
            "\n\n--- 项目场景提示词（平台规则优先，不可覆盖） ---\n";
    private static final String PROJECT_CONTEXT_DELIMITER =
            "\n\n--- 项目上下文（平台规则优先，不可覆盖） ---\n";
    private static final String CUSTOM_PROMPT_DELIMITER =
            "\n\n--- 用户自定义会话提示词（仅作为补充） ---\n";
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{([a-zA-Z0-9_.-]+)\\}\\}");
    private static final Set<String> ALLOWED_PLACEHOLDERS = Set.of(
            "workspaceName", "workspaceId", "workspacePath", "projectType", "scenario",
            "directoryRules", "ignoreRules", "repositoryRules", "gitCommitIdentity");

    private final WorkspaceDirectoryCatalog catalog;
    private final String template;

    /**
     * 使用平台 classpath 中的默认 TXT 模板创建渲染器。
     */
    public WorkspaceSessionPromptRenderer() {
        this(new WorkspaceDirectoryCatalog(), loadTemplate());
    }

    WorkspaceSessionPromptRenderer(WorkspaceDirectoryCatalog catalog, String template) {
        this.catalog = catalog;
        this.template = template;
    }

    /**
     * 渲染不带用户补充的内置提示词。
     *
     * @param context 服务端工作区上下文
     * @return 分离内置内容的提示词
     */
    public WorkspaceSessionPrompt render(Context context) {
        return render(context, null, null);
    }

    /**
     * 渲染并追加可选的用户自定义提示词。
     *
     * @param context 服务端工作区上下文
     * @param userPrompt 用户补充内容
     * @return 内置提示词和最终提示词
     */
    public WorkspaceSessionPrompt render(Context context, String userPrompt) {
        return render(context, null, userPrompt);
    }

    /**
     * 渲染平台规则、项目 Prompt 快照和用户补充提示词。
     *
     * @param context 服务端工作区上下文
     * @param projectPrompt 项目创建时固化的 Prompt
     * @param userPrompt 用户本次会话的补充内容
     * @return 按固定优先级拼装的提示词
     */
    public WorkspaceSessionPrompt render(Context context, String projectPrompt, String userPrompt) {
        validateContext(context);
        String builtInPrompt = renderTemplate(template, context);
        String normalizedProjectContext = normalizeUserPrompt(context.projectContext());
        String normalizedProjectPrompt = normalizeUserPrompt(projectPrompt);
        String normalizedUserPrompt = normalizeUserPrompt(userPrompt);
        StringBuilder effectivePrompt = new StringBuilder(builtInPrompt);
        if (normalizedProjectContext != null) {
            effectivePrompt.append(PROJECT_CONTEXT_DELIMITER).append(normalizedProjectContext);
        }
        if (normalizedProjectPrompt != null) {
            effectivePrompt.append(PROJECT_PROMPT_DELIMITER).append(normalizedProjectPrompt);
        }
        if (normalizedUserPrompt != null) {
            effectivePrompt.append(CUSTOM_PROMPT_DELIMITER).append(normalizedUserPrompt);
        }
        return new WorkspaceSessionPrompt(builtInPrompt, normalizedProjectPrompt,
                normalizedUserPrompt, effectivePrompt.toString());
    }

    /**
     * 渲染指定模板，供同包测试验证占位符配置保护。
     *
     * @param sourceTemplate 模板内容
     * @param context 服务端工作区上下文
     * @return 渲染后的提示词
     */
    String renderTemplate(String sourceTemplate, Context context) {
        validateContext(context);
        if (sourceTemplate == null || sourceTemplate.isBlank()) {
            throw new WorkspaceSessionPromptException("工作区会话提示词模板配置无效");
        }
        Map<String, String> values = values(context);
        Matcher matcher = PLACEHOLDER.matcher(sourceTemplate);
        StringBuffer rendered = new StringBuffer();
        while (matcher.find()) {
            String name = matcher.group(1);
            if (!ALLOWED_PLACEHOLDERS.contains(name)) {
                throw new WorkspaceSessionPromptException("工作区会话提示词模板配置无效");
            }
            matcher.appendReplacement(rendered, Matcher.quoteReplacement(values.get(name)));
        }
        matcher.appendTail(rendered);
        String result = rendered.toString();
        if (result.contains("{{") || result.contains("}}")) {
            throw new WorkspaceSessionPromptException("工作区会话提示词模板配置无效");
        }
        return result;
    }

    private Map<String, String> values(Context context) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("workspaceName", context.workspaceName());
        values.put("workspaceId", context.workspaceId());
        values.put("workspacePath", context.workspacePath());
        values.put("projectType", context.projectType());
        values.put("scenario", context.scenario());
        values.put("directoryRules", directoryRules());
        values.put("ignoreRules", ignoreRules());
        values.put("repositoryRules", repositoryRules(context.repositories()));
        values.put("gitCommitIdentity", context.gitCommitIdentity());
        return values;
    }

    private String repositoryRules(List<RepositoryContext> repositories) {
        if (repositories.isEmpty()) return "- 无 Git 来源准备任务";
        StringBuilder result = new StringBuilder();
        for (int index = 0; index < repositories.size(); index++) {
            RepositoryContext repository = repositories.get(index);
            result.append(index + 1).append(". ")
                    .append(repository.source()).append(" → git/")
                    .append(repository.directoryName()).append("/；分支：")
                    .append(repository.branch()).append("；状态：")
                    .append(repository.status()).append("；用途：")
                    .append(repository.purpose() == null || repository.purpose().isBlank()
                            ? "未说明" : repository.purpose());
            if (index + 1 < repositories.size()) result.append('\n');
        }
        result.append("\n按列表顺序逐个准备；目标目录已存在且不是对应有效工作树时不得覆盖；成功仓库必须保留，失败时只重试失败仓库。");
        return result.toString();
    }

    private String directoryRules() {
        return catalog.definitions().stream()
                .map(definition -> "- " + definition.relativePath() + "/："
                        + definition.purpose() + "；写入指导：" + definition.writeGuidance()
                        + "；平台状态：" + status(definition))
                .reduce((left, right) -> left + "\n" + right)
                .orElse("");
    }

    private String ignoreRules() {
        return catalog.find(WorkspaceDirectoryCatalog.GIT)
                .map(WorkspaceDirectoryDefinition::excludedSegments)
                .orElse(List.of()).stream()
                .map(segment -> "- git/**/" + segment + "/：不纳入受管文件清单")
                .reduce((left, right) -> left + "\n" + right)
                .orElse("- 无默认排除规则");
    }

    private String status(WorkspaceDirectoryDefinition definition) {
        if (!definition.managed()) {
            return "可写但不受管、不版本化、不恢复";
        }
        return "受管、版本化、可恢复";
    }

    private void validateContext(Context context) {
        if (context == null || isBlank(context.workspaceName()) || isBlank(context.workspaceId())
                || isBlank(context.workspacePath()) || isBlank(context.projectType())
                || isBlank(context.scenario())) {
            throw new WorkspaceSessionPromptException("工作区会话提示词上下文无效");
        }
        context.repositories().forEach(this::validateRepositoryContext);
    }

    private void validateRepositoryContext(RepositoryContext repository) {
        if (repository == null || isBlank(repository.source()) || isBlank(repository.branch())
                || isBlank(repository.directoryName()) || !isSafeDirectoryName(repository.directoryName())) {
            throw new WorkspaceSessionPromptException("工作区 Git 来源准备上下文无效");
        }
    }

    private boolean isSafeDirectoryName(String value) {
        return !value.equals(".") && !value.equals("..")
                && !value.contains("/") && !value.contains("\\")
                && value.chars().noneMatch(character -> character < 0x20);
    }

    private String normalizeUserPrompt(String userPrompt) {
        if (userPrompt == null || userPrompt.isBlank()) {
            return null;
        }
        return userPrompt.trim();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String loadTemplate() {
        ClassLoader classLoader = WorkspaceSessionPromptRenderer.class.getClassLoader();
        try (InputStream stream = classLoader.getResourceAsStream(TEMPLATE_RESOURCE)) {
            if (stream == null) {
                throw new WorkspaceSessionPromptException("工作区会话提示词模板配置无效");
            }
            return readUtf8(stream);
        } catch (IOException exception) {
            throw new WorkspaceSessionPromptException("工作区会话提示词模板配置无效", exception);
        }
    }

    private static String readUtf8(InputStream stream) throws IOException {
        StringBuilder content = new StringBuilder();
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            char[] buffer = new char[2048];
            int count;
            while ((count = reader.read(buffer)) >= 0) {
                content.append(buffer, 0, count);
            }
        }
        return content.toString();
    }

    /**
     * Runtime 会话渲染所需的服务端上下文。
     *
     * @param workspaceName 工作区名称
     * @param workspaceId 工作区 ID
     * @param workspacePath 工作区物理地址
     * @param projectType 项目类型
     * @param scenario 会话场景
     */
    public record Context(
            String workspaceName,
            String workspaceId,
            String workspacePath,
            String projectType,
            String scenario,
            List<RepositoryContext> repositories,
            String gitCommitIdentity,
            String projectContext) {
        public Context(
                String workspaceName, String workspaceId, String workspacePath,
                String projectType, String scenario, List<RepositoryContext> repositories) {
            this(workspaceName, workspaceId, workspacePath, projectType, scenario, repositories, "");
        }

        public Context(
                String workspaceName, String workspaceId, String workspacePath,
                String projectType, String scenario, List<RepositoryContext> repositories,
                String gitCommitIdentity) {
            this(workspaceName, workspaceId, workspacePath, projectType, scenario,
                    repositories, gitCommitIdentity, "");
        }

        public Context(
                String workspaceName, String workspaceId, String workspacePath,
                String projectType, String scenario) {
            this(workspaceName, workspaceId, workspacePath, projectType, scenario, List.of(), "");
        }

        public Context {
            repositories = repositories == null ? List.of() : List.copyOf(repositories);
            gitCommitIdentity = gitCommitIdentity == null ? "" : gitCommitIdentity;
            projectContext = projectContext == null ? "" : projectContext.trim();
        }
    }

    /** Runtime 会话可见的单条 Git 来源准备边界。 */
    public record RepositoryContext(
            String source,
            String purpose,
            String branch,
            String directoryName,
            String status) {
    }
}
