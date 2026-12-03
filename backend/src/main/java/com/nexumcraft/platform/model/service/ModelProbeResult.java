package com.nexumcraft.platform.model.service;

import com.nexumcraft.platform.model.domain.ModelCapability;
import com.nexumcraft.platform.model.domain.ModelProbeStatus;
import com.nexumcraft.platform.model.domain.ModelType;
import java.time.Instant;
import java.util.List;

/**
 * 模型连接探测结果。
 *
 * @param status 探测状态
 * @param latencyMs 后端实测耗时
 * @param modelFound 是否发现目标模型
 * @param modelType 服务端识别出的模型类型
 * @param capabilities 服务端返回或识别出的能力
 * @param checkedAt 探测完成时间
 * @param message 面向用户的探测说明
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
public record ModelProbeResult(
        ModelProbeStatus status,
        Long latencyMs,
        boolean modelFound,
        ModelType modelType,
        List<ModelCapability> capabilities,
        Instant checkedAt,
        String message) {
    /**
     * 规范化探测能力集合。
     */
    public ModelProbeResult {
        capabilities = capabilities == null ? List.of() : List.copyOf(capabilities);
    }
}
