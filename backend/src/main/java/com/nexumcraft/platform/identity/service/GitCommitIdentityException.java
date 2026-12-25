package com.nexumcraft.platform.identity.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import java.util.Map;

/**
 * Git 提交人身份解析异常，只向调用方暴露稳定错误码和安全详情。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-25
 */
public class GitCommitIdentityException extends RuntimeException {
    private final ApiErrorCode errorCode;
    private final Map<String, Object> details;

    /**
     * 创建 Git 提交人身份异常。
     *
     * @param errorCode 稳定错误码
     */
    public GitCommitIdentityException(ApiErrorCode errorCode) {
        this(errorCode, Map.of());
    }

    /**
     * 创建带安全详情的 Git 提交人身份异常。
     *
     * @param errorCode 稳定错误码
     * @param details 面向调用方的安全详情
     */
    public GitCommitIdentityException(ApiErrorCode errorCode, Map<String, Object> details) {
        super(errorCode.message());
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
     * 返回安全错误详情。
     *
     * @return 错误详情
     */
    public Map<String, Object> getDetails() {
        return details;
    }
}
