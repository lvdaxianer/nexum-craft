package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import java.util.Map;

/** 工作区业务异常。 */
public class WorkspaceException extends RuntimeException {
    private final ApiErrorCode errorCode;
    private final Map<String, Object> details;

    public WorkspaceException(ApiErrorCode errorCode) {
        this(errorCode, Map.of());
    }

    public WorkspaceException(ApiErrorCode errorCode, Map<String, Object> details) {
        super(errorCode.message());
        this.errorCode = errorCode;
        this.details = details == null ? Map.of() : Map.copyOf(details);
    }

    public ApiErrorCode getErrorCode() { return errorCode; }
    public Map<String, Object> getDetails() { return details; }
}
