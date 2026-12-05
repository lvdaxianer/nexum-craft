package com.nexumcraft.platform.project.domain;

/** 项目初始化 Saga 的状态。 */
public enum ProjectProvisioningStatus {
    SUBMITTED,
    VALIDATING,
    PROJECT_CREATED,
    WORKSPACE_CREATED,
    REFERENCES_READY,
    SOURCE_READY,
    SESSION_BOUND,
    READY,
    FAILED
}
