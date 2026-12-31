package com.nexumcraft.platform.mcp.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.mcp.domain.McpDomainException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.stereotype.Component;

/**
 * 验证 Runtime 调用 MCP active-config 时使用的内部服务令牌和平台范围。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
@Component
public class McpRuntimeServiceAuthenticator {
    private static final String BEARER_PREFIX = "Bearer ";

    private final String expectedToken;
    private final String expectedPlatformId;

    /**
     * 创建 Runtime MCP 服务鉴权器。
     *
     * @param expectedToken Backend 与 Runtime 共享的服务令牌
     * @param expectedPlatformId Backend 当前平台标识
     */
    public McpRuntimeServiceAuthenticator(
            @org.springframework.beans.factory.annotation.Value("${nexum.bridge.token:}")
            String expectedToken,
            @org.springframework.beans.factory.annotation.Value("${nexum.platform-id}")
            String expectedPlatformId) {
        this.expectedToken = normalize(expectedToken);
        this.expectedPlatformId = normalize(expectedPlatformId);
    }

    /**
     * 校验内部服务令牌和平台范围。
     *
     * @param authorization Authorization 请求头
     * @param requestedPlatformId Runtime 声明的平台标识
     * @return 已校验的平台标识
     */
    public String authenticate(String authorization, String requestedPlatformId) {
        String candidateToken = parseBearer(authorization);
        // 配置缺失、凭证缺失或令牌不匹配时统一拒绝，避免泄露鉴权配置状态。
        if (expectedToken.isEmpty() || expectedPlatformId.isEmpty() || candidateToken.isEmpty()
                || !constantTimeEquals(expectedToken, candidateToken)) {
            throw new McpDomainException(ApiErrorCode.UNAUTHORIZED);
        }
        // Runtime 只能读取当前 Backend 平台的全局 MCP 集合。
        if (requestedPlatformId == null || !constantTimeEquals(
                expectedPlatformId, requestedPlatformId.trim())) {
            throw new McpDomainException(ApiErrorCode.FORBIDDEN);
        }
        return expectedPlatformId;
    }

    /**
     * 解析 Bearer 令牌并去除首尾空白。
     *
     * @param authorization Authorization 请求头
     * @return 令牌正文，格式不正确时返回空字符串
     */
    private String parseBearer(String authorization) {
        // 非 Bearer 请求不进入令牌比较，统一按缺失令牌处理。
        if (authorization == null || !authorization.startsWith(BEARER_PREFIX)) return "";
        return normalize(authorization.substring(BEARER_PREFIX.length()));
    }

    /**
     * 标准化配置值或请求值。
     *
     * @param value 原始字符串
     * @return 去除首尾空白的字符串，空值转换为空字符串
     */
    private String normalize(String value) {
        return value == null ? "" : value.trim();
    }

    /**
     * 使用常量时间比较避免令牌长度内容侧信道。
     *
     * @param expected 期望值
     * @param candidate 请求值
     * @return 两个值是否相等
     */
    private boolean constantTimeEquals(String expected, String candidate) {
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                candidate.getBytes(StandardCharsets.UTF_8));
    }
}
