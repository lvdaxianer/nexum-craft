package com.nexumcraft.platform.workspace.service;

/**
 * 工作区会话提示词配置异常。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public class WorkspaceSessionPromptException extends IllegalStateException {
    /**
     * 创建提示词配置异常。
     *
     * @param message 稳定的内部异常消息
     */
    public WorkspaceSessionPromptException(String message) {
        super(message);
    }

    /**
     * 创建带底层原因的提示词配置异常。
     *
     * @param message 稳定的内部异常消息
     * @param cause 底层异常
     */
    public WorkspaceSessionPromptException(String message, Throwable cause) {
        super(message, cause);
    }
}
