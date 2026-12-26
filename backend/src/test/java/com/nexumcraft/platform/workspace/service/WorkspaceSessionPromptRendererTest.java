package com.nexumcraft.platform.workspace.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 验证工作区会话内置提示词的模板加载、动态注入和组合优先级。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
class WorkspaceSessionPromptRendererTest {
    private final WorkspaceSessionPromptRenderer renderer = new WorkspaceSessionPromptRenderer();
    private final WorkspaceSessionPromptRenderer.Context context =
            new WorkspaceSessionPromptRenderer.Context(
                    "演示工作区", "workspace-1", "/srv/workspaces/workspace-1", "git", "delivery");

    /** 模板必须从独立 TXT 加载，并注入所有服务端工作区上下文。 */
    @Test
    void shouldRenderStandaloneTemplateWithWorkspaceContext() {
        WorkspaceSessionPrompt prompt = renderer.render(context);

        assertThat(prompt.builtInPrompt()).contains("演示工作区");
        assertThat(prompt.builtInPrompt()).contains("workspace-1");
        assertThat(prompt.builtInPrompt()).contains("/srv/workspaces/workspace-1");
        assertThat(prompt.builtInPrompt()).contains("git");
        assertThat(prompt.builtInPrompt()).contains("delivery");
        assertThat(prompt.builtInPrompt()).contains("references/");
        assertThat(prompt.builtInPrompt()).contains("artifacts/");
        assertThat(prompt.builtInPrompt()).contains("git/");
        assertThat(prompt.builtInPrompt()).contains("other/");
        assertThat(prompt.builtInPrompt()).doesNotContain("{{");
        assertThat(prompt.effectivePrompt()).isEqualTo(prompt.builtInPrompt());
    }

    /** 用户自定义提示词只能追加，不能覆盖平台内置规则。 */
    @Test
    void shouldKeepBuiltInPromptBeforeOptionalCustomPrompt() {
        WorkspaceSessionPrompt prompt = renderer.render(context, "只补充本次任务：生成接口文档");

        assertThat(prompt.effectivePrompt()).startsWith(prompt.builtInPrompt());
        assertThat(prompt.effectivePrompt()).contains("--- 用户自定义会话提示词（仅作为补充） ---");
        assertThat(prompt.effectivePrompt()).endsWith("只补充本次任务：生成接口文档");
        assertThat(prompt.userPrompt()).isEqualTo("只补充本次任务：生成接口文档");
    }

    /** 项目 Prompt 必须位于内置规则之后、用户补充之前。 */
    @Test
    void shouldRenderProjectPromptBeforeUserPrompt() {
        WorkspaceSessionPrompt prompt = renderer.render(context, "你是架构师", "输出 Markdown");

        assertThat(prompt.projectPrompt()).isEqualTo("你是架构师");
        assertThat(prompt.userPrompt()).isEqualTo("输出 Markdown");
        assertThat(prompt.effectivePrompt()).containsSubsequence(
                prompt.builtInPrompt(), "--- 项目场景提示词（平台规则优先，不可覆盖） ---",
                "你是架构师", "--- 用户自定义会话提示词（仅作为补充） ---", "输出 Markdown");
    }

    /** 项目上下文必须位于平台规则之后、模板 Prompt 和用户补充之前，并且只出现一次。 */
    @Test
    void shouldRenderCurrentProjectContextOnceBeforeTemplatePrompt() {
        WorkspaceSessionPromptRenderer.Context projectContext =
                new WorkspaceSessionPromptRenderer.Context(
                        "演示工作区", "workspace-1", "/srv/workspaces/workspace-1", "git", "delivery",
                        List.of(), "", "订单项目长期上下文：保持接口兼容。");

        WorkspaceSessionPrompt prompt = renderer.render(projectContext, "模板 Prompt", "用户补充");

        assertThat(prompt.effectivePrompt()).containsSubsequence(
                prompt.builtInPrompt(), "--- 项目上下文（平台规则优先，不可覆盖） ---",
                "订单项目长期上下文：保持接口兼容。",
                "--- 项目场景提示词（平台规则优先，不可覆盖） ---", "模板 Prompt",
                "--- 用户自定义会话提示词（仅作为补充） ---", "用户补充");
        assertThat(prompt.effectivePrompt().split("订单项目长期上下文：保持接口兼容。", -1)).hasSize(2);
    }

    /** 空项目上下文不应生成上下文段落或占位文本。 */
    @Test
    void shouldOmitEmptyProjectContext() {
        WorkspaceSessionPrompt prompt = renderer.render(context, "模板 Prompt", null);

        assertThat(prompt.effectivePrompt()).doesNotContain("项目上下文（平台规则优先，不可覆盖）");
        assertThat(prompt.effectivePrompt()).doesNotContain("null");
    }

    /** 多仓库会话规则必须保留来源、目标目录和分支，并声明独立失败重试边界。 */
    @Test
    void shouldRenderIndependentRepositoryPreparationBoundaries() {
        WorkspaceSessionPrompt prompt = renderer.render(new WorkspaceSessionPromptRenderer.Context(
                "代码工作区", "workspace-1", "/srv/workspaces/workspace-1", "git", "delivery",
                List.of(
                        new WorkspaceSessionPromptRenderer.RepositoryContext(
                                "https://git.example.com/team/frontend.git", "前端", "main", "frontend", "PENDING"),
                        new WorkspaceSessionPromptRenderer.RepositoryContext(
                                "https://git.example.com/team/backend.git", "后端", "develop", "backend", "PENDING"))));

        assertThat(prompt.builtInPrompt()).contains("https://git.example.com/team/frontend.git");
        assertThat(prompt.builtInPrompt()).contains("git/frontend/");
        assertThat(prompt.builtInPrompt()).contains("https://git.example.com/team/backend.git");
        assertThat(prompt.builtInPrompt()).contains("git/backend/");
        assertThat(prompt.builtInPrompt()).contains("main");
        assertThat(prompt.builtInPrompt()).contains("develop");
        assertThat(prompt.builtInPrompt()).contains("只重试失败仓库");
    }

    /** 会话提示词必须声明当前会话实际强制使用的 Git 提交人。 */
    @Test
    void shouldRenderForcedGitCommitIdentity() {
        WorkspaceSessionPrompt prompt = renderer.render(new WorkspaceSessionPromptRenderer.Context(
                "代码工作区", "workspace-1", "/srv/workspaces/workspace-1", "git", "delivery",
                List.of(), "当前强制提交人：Alice <alice@example.com>。"));

        assertThat(prompt.builtInPrompt()).contains("当前强制提交人：Alice <alice@example.com>。");
    }

    /** 模板出现未知占位符时必须以稳定配置异常失败。 */
    @Test
    void shouldRejectUnknownPlaceholder() {
        assertThatThrownBy(() -> renderer.renderTemplate("{{workspaceName}} {{unknown}}", context))
                .isInstanceOf(WorkspaceSessionPromptException.class)
                .hasMessage("工作区会话提示词模板配置无效");
    }

    /** 动态上下文缺失时必须拒绝渲染，避免把空值发送给 Runtime。 */
    @Test
    void shouldRejectMissingContextValue() {
        WorkspaceSessionPromptRenderer.Context invalid =
                new WorkspaceSessionPromptRenderer.Context("", "workspace-1", "/srv/workspaces/workspace-1", "git", "delivery");

        assertThatThrownBy(() -> renderer.render(invalid))
                .isInstanceOf(WorkspaceSessionPromptException.class)
                .hasMessage("工作区会话提示词上下文无效");
    }
}
