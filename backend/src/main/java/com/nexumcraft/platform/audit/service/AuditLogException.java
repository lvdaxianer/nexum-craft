package com.nexumcraft.platform.audit.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;

/**
 * 审计查询业务异常，只暴露稳定错误码。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
public class AuditLogException extends RuntimeException {
    private final ApiErrorCode errorCode;

    /**
     * 创建审计业务异常。
     *
     * @param errorCode 对外稳定错误码
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    public AuditLogException(ApiErrorCode errorCode) {
        super(errorCode.message());
        this.errorCode = errorCode;
    }

    /**
     * 返回对外稳定错误码。
     *
     * @return 错误码
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    public ApiErrorCode getErrorCode() {
        return errorCode;
    }
}
