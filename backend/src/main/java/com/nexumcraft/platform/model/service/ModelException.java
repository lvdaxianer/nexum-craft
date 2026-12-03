package com.nexumcraft.platform.model.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;

/**
 * 模型管理业务异常，只向调用方暴露稳定错误码。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
public class ModelException extends RuntimeException {
    private final ApiErrorCode errorCode;

    /**
     * 创建模型业务异常。
     *
     * @param errorCode 对外稳定错误码
     */
    public ModelException(ApiErrorCode errorCode) {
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
