package com.nexumcraft.platform.model.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 平台支持的模型类型。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
public enum ModelType {
    /** 文本生成模型。 */
    TEXT_GENERATION("text-generation"),
    /** 支持文本和图像等多种输入的模型。 */
    MULTIMODAL("multimodal");

    private final String value;

    ModelType(String value) {
        this.value = value;
    }

    /**
     * 返回对外协议值。
     *
     * @return 模型类型协议值
     */
    @JsonValue
    public String value() {
        return value;
    }

    /**
     * 将协议值解析为模型类型。
     *
     * @param value 协议值
     * @return 模型类型
     */
    @JsonCreator
    public static ModelType fromValue(String value) {
        for (ModelType type : values()) {
            if (type.value.equalsIgnoreCase(value) || type.name().equalsIgnoreCase(value)) {
                return type;
            }
        }
        throw new IllegalArgumentException("不支持的模型类型");
    }
}
