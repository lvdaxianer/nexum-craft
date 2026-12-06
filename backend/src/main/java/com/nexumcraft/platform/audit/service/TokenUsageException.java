package com.nexumcraft.platform.audit.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import java.util.Map;

/** Token 用量接收边界的安全业务异常。 */
public class TokenUsageException extends RuntimeException {
    private final ApiErrorCode errorCode;
    private final Map<String, Object> details;

    /**
     * 创建 Token 用量接收异常。
     *
     * @param errorCode 稳定错误码
     * @param details 安全错误详情
     */
    public TokenUsageException(ApiErrorCode errorCode, Map<String, Object> details) {
        super(errorCode.message());
        this.errorCode = errorCode;
        this.details = details == null ? Map.of() : Map.copyOf(details);
    }

    public ApiErrorCode getErrorCode() { return errorCode; }
    public Map<String, Object> getDetails() { return details; }
}
