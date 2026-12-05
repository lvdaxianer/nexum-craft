package com.nexumcraft.platform.project.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * 项目来源类型。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public enum ProjectType {
    /** 远程 Git 仓库。 */
    GIT("git"),
    /** 服务器上的普通目录。 */
    FOLDER("folder"),
    /** 新建空白探索目录。 */
    BLANK("blank");

    private final String value;

    ProjectType(String value) {
        this.value = value;
    }

    @JsonValue
    public String value() {
        return value;
    }

    @JsonCreator
    public static ProjectType fromValue(String value) {
        for (ProjectType type : values()) {
            if (type.value.equalsIgnoreCase(value) || type.name().equalsIgnoreCase(value)) {
                return type;
            }
        }
        throw new IllegalArgumentException("不支持的项目类型");
    }
}
