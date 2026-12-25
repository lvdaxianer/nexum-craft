package com.nexumcraft.platform.project.service;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.identity.service.GitCredentialException;
import com.nexumcraft.platform.identity.service.GitCredentialMaterial;
import com.nexumcraft.platform.identity.service.GitCredentialService;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.domain.ProjectRepositoryConfiguration;
import com.nexumcraft.platform.project.repository.ProjectRepositoryConfigurationRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 在平台边界内准备项目的多 Git 来源，并保留逐仓库失败状态。 */
@Service
public class GitSourcePreparationService {
    private final ProjectRepositoryConfigurationRepository repository;
    private final GitCredentialService credentialService;
    private final GitCloneExecutor cloneExecutor;

    public GitSourcePreparationService(
            ProjectRepositoryConfigurationRepository repository,
            GitCredentialService credentialService,
            GitCloneExecutor cloneExecutor) {
        this.repository = repository;
        this.credentialService = credentialService;
        this.cloneExecutor = cloneExecutor;
    }

    /** 准备尚未 READY 的仓库；已成功仓库在重试时保持不变。 */
    @Transactional
    public GitSourcePreparationResult prepare(
            AuthenticatedUser actor, ProjectConfiguration project, Path workspaceDirectory) {
        Path workspace = workspaceDirectory.toAbsolutePath().normalize();
        Path gitRoot = workspace.resolve("git").normalize();
        try {
            Files.createDirectories(gitRoot);
        } catch (IOException exception) {
            throw new ProjectException(com.nexumcraft.platform.common.api.ApiErrorCode.ROOT_UNAVAILABLE);
        }
        List<ProjectRepositoryConfiguration> repositories = repository
                .findByPlatformIdAndProjectIdOrderBySortOrderAscIdAsc(
                        project.getPlatformId(), project.getId());
        boolean allReady = true;
        for (ProjectRepositoryConfiguration configuration : repositories) {
            if (configuration.getStatus()
                    == com.nexumcraft.platform.project.domain.ProjectRepositoryPreparationStatus.READY) {
                continue;
            }
            configuration.markProcessing();
            repository.saveAndFlush(configuration);
            GitCloneResult result;
            try {
                Optional<GitCredentialMaterial> credential = credentialService.resolve(
                        actor, configuration.getSource());
                result = cloneExecutor.clone(gitRoot, configuration, credential.orElse(null));
            } catch (GitCredentialException exception) {
                result = GitCloneResult.failure(
                        exception.getErrorCode().code(), exception.getErrorCode().message());
            }
            if (result.success()) {
                configuration.markReady();
            } else {
                configuration.markFailed(result.errorCode(), result.errorMessage(), true);
                allReady = false;
            }
            repository.saveAndFlush(configuration);
        }
        return new GitSourcePreparationResult(allReady);
    }
}
