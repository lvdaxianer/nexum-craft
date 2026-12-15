package com.nexumcraft.platform.session.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import java.util.Map;

/** 快速会话服务对外可识别的业务异常。 */
public class ConversationSessionException extends RuntimeException {
    private final ApiErrorCode errorCode;
    private final Map<String, Object> details;

    public ConversationSessionException(ApiErrorCode errorCode) {
        this(errorCode, Map.of());
    }

    public ConversationSessionException(ApiErrorCode errorCode, Map<String, Object> details) {
        super(errorCode.message());
        this.errorCode = errorCode;
        this.details = details == null ? Map.of() : Map.copyOf(details);
    }

    public ApiErrorCode getErrorCode() { return errorCode; }
    public Map<String, Object> getDetails() { return details; }
}
