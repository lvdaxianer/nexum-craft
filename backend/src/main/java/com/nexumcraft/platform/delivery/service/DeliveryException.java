package com.nexumcraft.platform.delivery.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import java.util.Map;

public class DeliveryException extends RuntimeException {
    private final ApiErrorCode errorCode;
    private final Map<String, Object> details;

    public DeliveryException(ApiErrorCode errorCode) {
        this(errorCode, Map.of());
    }

    public DeliveryException(ApiErrorCode errorCode, Map<String, Object> details) {
        super(errorCode.message());
        this.errorCode = errorCode;
        this.details = details == null ? Map.of() : Map.copyOf(details);
    }

    public ApiErrorCode getErrorCode() { return errorCode; }
    public Map<String, Object> getDetails() { return details; }
}
