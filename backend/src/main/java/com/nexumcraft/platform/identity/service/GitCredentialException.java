package com.nexumcraft.platform.identity.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import java.util.Map;

/** Git 凭据领域异常，只向调用方暴露稳定错误码和安全详情。 */
public class GitCredentialException extends RuntimeException {
    private final ApiErrorCode errorCode;
    private final Map<String, Object> details;

    public GitCredentialException(ApiErrorCode errorCode) {
        this(errorCode, Map.of());
    }

    public GitCredentialException(ApiErrorCode errorCode, Map<String, Object> details) {
        super(errorCode.message());
        this.errorCode = errorCode;
        this.details = details == null ? Map.of() : Map.copyOf(details);
    }

    public ApiErrorCode getErrorCode() { return errorCode; }
    public Map<String, Object> getDetails() { return details; }
}
