package com.nexumcraft.platform.project.web;

import com.nexumcraft.platform.project.domain.ProjectRepositoryConfiguration;

/** 项目 Git 仓库配置响应。 */
public record ProjectRepositoryResponse(
        String source,
        String purpose,
        String branch,
        String directoryName,
        String status,
        String errorCode,
        String errorMessage,
        boolean retryable) {
    public ProjectRepositoryResponse(
            String source, String purpose, String branch, String directoryName) {
        this(source, purpose, branch, directoryName, "PENDING", null, null, true);
    }

    public static ProjectRepositoryResponse from(ProjectRepositoryConfiguration configuration) {
        return new ProjectRepositoryResponse(
                configuration.getSource(), configuration.getPurpose(), configuration.getBranch(),
                configuration.getDirectoryName(), configuration.getStatus().name(),
                configuration.getErrorCode(), configuration.getErrorMessage(),
                configuration.isRetryable());
    }
}
