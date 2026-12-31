package com.nexumcraft.platform.mcp.domain;

/**
 * MCP 连接传输类型。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
public enum McpTransportType {
    /** 基于 HTTP(S) 的 MCP 连接。 */
    HTTP,
    /** 基于独立进程标准输入输出的 MCP 连接。 */
    STDIO
}
