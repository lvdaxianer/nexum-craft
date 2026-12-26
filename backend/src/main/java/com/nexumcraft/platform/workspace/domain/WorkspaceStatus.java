package com.nexumcraft.platform.workspace.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** 工作区运行状态。 */
public enum WorkspaceStatus {
    READY("ready"),
    RUNNING("running"),
    PAUSED("paused"),
    RECOVERING("recovering"),
    DELETING("deleting");

    private final String value;

    WorkspaceStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String value() {
        return value;
    }

    @JsonCreator
    public static WorkspaceStatus fromValue(String value) {
        for (WorkspaceStatus status : values()) {
            if (status.value.equalsIgnoreCase(value)) return status;
        }
        throw new IllegalArgumentException("Unsupported workspace status: " + value);
    }
}
