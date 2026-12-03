package com.nexumcraft.platform.model.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 平台支持的模型服务来源。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
public enum ModelServiceSource {
    /** 公司统一模型网关。 */
    COMPANY_GATEWAY("company-gateway"),
    /** 私有化推理节点。 */
    PRIVATE_INFERENCE_NODE("private-inference-node"),
    /** 本地模型服务。 */
    LOCAL_MODEL_SERVICE("local-model-service"),
    /** OpenAI 兼容协议网关。 */
    OPENAI_COMPATIBLE_GATEWAY("openai-compatible-gateway");

    private final String value;

    ModelServiceSource(String value) {
        this.value = value;
    }

    /**
     * 返回对外协议值。
     *
     * @return 服务来源协议值
     */
    @JsonValue
    public String value() {
        return value;
    }

    /**
     * 将协议值解析为服务来源。
     *
     * @param value 协议值
     * @return 服务来源
     */
    @JsonCreator
    public static ModelServiceSource fromValue(String value) {
        for (ModelServiceSource source : values()) {
            if (source.value.equalsIgnoreCase(value)
                    || source.name().equalsIgnoreCase(value)) {
                return source;
            }
        }
        throw new IllegalArgumentException("不支持的模型服务来源");
    }
}
