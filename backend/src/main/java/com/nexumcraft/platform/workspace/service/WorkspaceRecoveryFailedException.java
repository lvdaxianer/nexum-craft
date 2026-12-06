package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import java.util.Map;

/** 灾备恢复失败；事务提交 RECOVERING 状态以支持显式重试。 */
public class WorkspaceRecoveryFailedException extends WorkspaceException {
    /** 创建可重试恢复异常。 */
    public WorkspaceRecoveryFailedException() {
        this(Map.of("retryable", true, "workspaceStatus", "recovering"));
    }

    /** 创建带安全详情的可重试恢复异常。 */
    public WorkspaceRecoveryFailedException(Map<String, Object> details) {
        super(ApiErrorCode.WORKSPACE_RECOVERY_FAILED, details);
    }
}
