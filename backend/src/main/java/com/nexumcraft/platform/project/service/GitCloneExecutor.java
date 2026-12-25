package com.nexumcraft.platform.project.service;

import com.nexumcraft.platform.identity.service.GitCredentialMaterial;
import com.nexumcraft.platform.project.domain.ProjectRepositoryConfiguration;
import java.nio.file.Path;

/** 平台边界内执行单个 Git Clone 的端口。 */
public interface GitCloneExecutor {
    GitCloneResult clone(
            Path gitRoot, ProjectRepositoryConfiguration repository, GitCredentialMaterial credential);
}
