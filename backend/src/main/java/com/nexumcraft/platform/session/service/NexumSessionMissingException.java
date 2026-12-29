package com.nexumcraft.platform.session.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.project.service.ProjectException;
import java.util.Map;

/**
 * 表示 Runtime 明确报告平台绑定的 Session 已不存在。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-29
 */
public class NexumSessionMissingException extends ProjectException {
    /** 创建可由工作区会话恢复流程识别的缺失 Session 异常。 */
    public NexumSessionMissingException() {
        super(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE,
                Map.of("reason", "Runtime Session 不存在，可重试工作区会话恢复"));
    }
}
