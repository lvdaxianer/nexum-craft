package com.nexumcraft.platform.project.web;

import com.nexumcraft.platform.project.domain.ProjectRepositoryConfiguration;

/** 项目 Git 仓库配置响应。 */
public record ProjectRepositoryResponse(
        String source,
        String purpose,
        String branch,
        String directoryName) {
    public static ProjectRepositoryResponse from(ProjectRepositoryConfiguration configuration) {
        return new ProjectRepositoryResponse(
                configuration.getSource(), configuration.getPurpose(), configuration.getBranch(),
                configuration.getDirectoryName());
    }
}
