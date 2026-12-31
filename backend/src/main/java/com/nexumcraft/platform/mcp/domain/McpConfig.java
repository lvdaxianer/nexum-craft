package com.nexumcraft.platform.mcp.domain;

import java.util.List;
import java.util.Map;

/**
 * 经过白名单和传输安全校验的 MCP 配置快照。
 *
 * @param name MCP 名称
 * @param description MCP 描述
 * @param transport 传输类型
 * @param url HTTP(S) 地址
 * @param headers HTTP 请求头
 * @param command stdio 命令
 * @param args stdio 参数
 * @param cwd stdio 工作目录
 * @param env stdio 环境变量引用
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
public record McpConfig(
        String name,
        String description,
        McpTransportType transport,
        String url,
        Map<String, String> headers,
        String command,
        List<String> args,
        String cwd,
        Map<String, String> env) {
    /**
     * 复制集合字段，确保配置快照不可变。
     */
    public McpConfig {
        headers = headers == null ? Map.of() : Map.copyOf(headers);
        args = args == null ? List.of() : List.copyOf(args);
        env = env == null ? Map.of() : Map.copyOf(env);
    }
}
