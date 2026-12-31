package com.nexumcraft.platform.mcp.service;

/**
 * MCP 配置不满足格式或安全边界时抛出的稳定领域异常。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
public class McpConfigValidationException extends RuntimeException {
    /**
     * 创建配置校验异常。
     *
     * @param message 面向内部的安全校验原因
     */
    public McpConfigValidationException(String message) {
        super(message);
    }
}
