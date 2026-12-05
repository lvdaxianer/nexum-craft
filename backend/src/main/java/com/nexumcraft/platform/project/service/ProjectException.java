package com.nexumcraft.platform.project.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import java.util.Map;

/**
 * 项目管理业务异常。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public class ProjectException extends RuntimeException {
    private final ApiErrorCode errorCode;
    private final Map<String, Object> details;

    public ProjectException(ApiErrorCode errorCode) {
        this(errorCode, Map.of());
    }

    public ProjectException(ApiErrorCode errorCode, Map<String, Object> details) {
        super(errorCode.message());
        this.errorCode = errorCode;
        this.details = details == null ? Map.of() : Map.copyOf(details);
    }

    public ApiErrorCode getErrorCode() { return errorCode; }
    public Map<String, Object> getDetails() { return details; }
}
