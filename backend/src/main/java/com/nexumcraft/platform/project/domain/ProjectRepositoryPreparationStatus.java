package com.nexumcraft.platform.project.domain;

/** 单个项目 Git 仓库的来源准备状态。 */
public enum ProjectRepositoryPreparationStatus {
    PENDING,
    PROCESSING,
    READY,
    FAILED
}
