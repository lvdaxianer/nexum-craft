package com.nexumcraft.platform.mcp.domain;

import com.nexumcraft.platform.common.api.ApiErrorCode;

/**
 * MCP 领域状态或范围不满足时抛出的业务异常。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
public class McpDomainException extends RuntimeException {
    private final ApiErrorCode errorCode;

    /**
     * 创建 MCP 领域异常。
     *
     * @param errorCode 稳定错误码
     */
    public McpDomainException(ApiErrorCode errorCode) {
        super(errorCode.message());
        this.errorCode = errorCode;
    }

    /**
     * 返回稳定错误码。
     *
     * @return 错误码
     */
    public ApiErrorCode getErrorCode() {
        return errorCode;
    }
}
