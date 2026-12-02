package com.nexumcraft.platform.organization.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;

/**
 * 组织查询中的安全业务异常，只暴露稳定错误码。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public class OrganizationException extends RuntimeException {
    private final ApiErrorCode errorCode;

    /**
     * 创建组织业务异常。
     *
     * @param errorCode 对外稳定错误码
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public OrganizationException(ApiErrorCode errorCode) {
        super(errorCode.message());
        this.errorCode = errorCode;
    }

    /**
     * 返回对外稳定错误码。
     *
     * @return 错误码
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public ApiErrorCode getErrorCode() {
        return errorCode;
    }
}
