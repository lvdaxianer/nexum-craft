package com.nexumcraft.platform.scenario.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;

/** 场景模板领域规则异常。 */
public class ScenarioTemplateDomainException extends RuntimeException {
    private final ApiErrorCode errorCode;

    /** 创建场景模板领域异常。 */
    public ScenarioTemplateDomainException(ApiErrorCode errorCode) {
        super(errorCode.code());
        this.errorCode = errorCode;
    }

    /** 返回稳定业务错误码。 */
    public ApiErrorCode getErrorCode() {
        return errorCode;
    }
}
