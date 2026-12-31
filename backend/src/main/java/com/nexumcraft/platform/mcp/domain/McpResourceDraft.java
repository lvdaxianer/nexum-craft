package com.nexumcraft.platform.mcp.domain;

/**
 * MCP 资源和版本共用的受控持久化草稿。
 *
 * @param config 已通过安全校验的配置
 * @param originalFilename 原始文件名
 * @param contentType 上传媒体类型
 * @param fileSize 文件大小
 * @param sha256 配置摘要
 * @param configJson 受控配置正文
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
public record McpResourceDraft(
        McpConfig config,
        String originalFilename,
        String contentType,
        long fileSize,
        String sha256,
        String configJson) {
}
