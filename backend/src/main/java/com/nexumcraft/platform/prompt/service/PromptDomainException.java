package com.nexumcraft.platform.prompt.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;

/**
 * Prompt 领域规则异常。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-10
 */
public class PromptDomainException extends RuntimeException {
    private final ApiErrorCode errorCode;

    /**
     * 创建 Prompt 领域异常。
     *
     * @param errorCode 稳定业务错误码
     */
    public PromptDomainException(ApiErrorCode errorCode) {
        super(errorCode.code());
        this.errorCode = errorCode;
    }

    /**
     * 返回稳定业务错误码。
     *
     * @return 错误码
     */
    public ApiErrorCode getErrorCode() {
        return errorCode;
    }
}
