package com.nexumcraft.platform.model.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import java.util.Map;

/**
 * 模型管理业务异常，只向调用方暴露稳定错误码。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
public class ModelException extends RuntimeException {
    private final ApiErrorCode errorCode;
    private final Map<String, Object> details;

    /**
     * 创建模型业务异常。
     *
     * @param errorCode 对外稳定错误码
     */
    public ModelException(ApiErrorCode errorCode) {
        super(errorCode.message());
        this.errorCode = errorCode;
        this.details = Map.of();
    }

    /**
     * 创建带安全详情的模型业务异常。
     *
     * @param errorCode 稳定错误码
     * @param message 面向用户的安全提示
     * @param details 安全结构化详情
     */
    public ModelException(ApiErrorCode errorCode, String message, Map<String, Object> details) {
        super(message);
        this.errorCode = errorCode;
        this.details = details == null ? Map.of() : Map.copyOf(details);
    }

    /**
     * 返回稳定错误码。
     *
     * @return 错误码
     */
    public ApiErrorCode getErrorCode() {
        return errorCode;
    }

    /**
     * 返回安全结构化详情。
     *
     * @return 错误详情
     */
    public Map<String, Object> getDetails() {
        return details;
    }
}
