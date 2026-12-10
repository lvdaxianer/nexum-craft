package com.nexumcraft.platform.project.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** 项目使用的云端工作场景。 */
public enum ProjectScenario {
    /** 长期资料问答。 */
    QA("qa"),
    /** 需求到交付的代码工作流。 */
    DELIVERY("delivery"),
    /** 自定义 Prompt 与 Skill 组合场景。 */
    CUSTOM("custom");

    private final String value;

    ProjectScenario(String value) {
        this.value = value;
    }

    @JsonValue
    public String value() {
        return value;
    }

    @JsonCreator
    public static ProjectScenario fromValue(String value) {
        for (ProjectScenario scenario : values()) {
            if (scenario.value.equalsIgnoreCase(value) || scenario.name().equalsIgnoreCase(value)) {
                return scenario;
            }
        }
        throw new IllegalArgumentException("不支持的项目场景");
    }
}
