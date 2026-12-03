package com.nexumcraft.platform.model.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 平台支持的模型能力标签。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
public enum ModelCapability {
    /** 文本输入能力。 */
    TEXT_INPUT("text-input"),
    /** 代码生成能力。 */
    CODE_GENERATION("code-generation"),
    /** 代码补全能力。 */
    CODE_COMPLETION("code-completion"),
    /** 代码分析能力。 */
    CODE_ANALYSIS("code-analysis"),
    /** 复杂推理能力。 */
    REASONING("reasoning"),
    /** 长上下文能力。 */
    LONG_CONTEXT("long-context"),
    /** 图片输入能力。 */
    IMAGE_INPUT("image-input"),
    /** 图片理解能力。 */
    IMAGE_UNDERSTANDING("image-understanding"),
    /** 工具调用能力。 */
    TOOL_CALLING("tool-calling"),
    /** 函数调用能力。 */
    FUNCTION_CALLING("function-calling"),
    /** 流式输出能力。 */
    STREAMING("streaming");

    private final String value;

    ModelCapability(String value) {
        this.value = value;
    }

    /**
     * 返回对外协议值。
     *
     * @return 能力标签协议值
     */
    @JsonValue
    public String value() {
        return value;
    }

    /**
     * 将协议值解析为能力标签。
     *
     * @param value 协议值
     * @return 能力标签
     */
    @JsonCreator
    public static ModelCapability fromValue(String value) {
        for (ModelCapability capability : values()) {
            if (capability.value.equalsIgnoreCase(value)
                    || capability.name().equalsIgnoreCase(value)) {
                return capability;
            }
        }
        throw new IllegalArgumentException("不支持的模型能力标签");
    }
}
