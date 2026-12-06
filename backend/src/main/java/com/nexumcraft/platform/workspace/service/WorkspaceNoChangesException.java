package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import java.util.Map;

/** 当前工作副本没有新变化；该异常不应回滚首次自动创建的 baseline。 */
public class WorkspaceNoChangesException extends WorkspaceException {
    /** 创建无变化业务异常。 */
    public WorkspaceNoChangesException(Map<String, Object> details) {
        super(ApiErrorCode.NO_CHANGES, details);
    }
}
