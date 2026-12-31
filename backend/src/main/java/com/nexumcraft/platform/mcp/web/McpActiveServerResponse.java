package com.nexumcraft.platform.mcp.web;

import com.nexumcraft.platform.mcp.domain.McpTransportType;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Runtime active-config 中的单个 MCP 安全配置。
 *
 * @param id 资源标识
 * @param name 资源名称
 * @param version 当前版本
 * @param transport 传输类型
 * @param url HTTP 地址
 * @param headers HTTP 请求头引用
 * @param command stdio 命令
 * @param args stdio 参数
 * @param cwd stdio 工作目录
 * @param env 环境变量引用
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
public record McpActiveServerResponse(
        UUID id,
        String name,
        long version,
        McpTransportType transport,
        String url,
        Map<String, String> headers,
        String command,
        List<String> args,
        String cwd,
        Map<String, String> env) {
}
