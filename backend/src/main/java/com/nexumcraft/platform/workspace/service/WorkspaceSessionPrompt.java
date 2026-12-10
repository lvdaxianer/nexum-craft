package com.nexumcraft.platform.workspace.service;

/**
 * 工作区会话提示词，区分平台内置规则和用户补充内容。
 *
 * @param builtInPrompt 平台内置提示词
 * @param projectPrompt 项目快照提示词
 * @param userPrompt 用户自定义补充提示词
 * @param effectivePrompt 发送给 Runtime 的最终提示词
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public record WorkspaceSessionPrompt(
        String builtInPrompt,
        String projectPrompt,
        String userPrompt,
        String effectivePrompt) {
}
