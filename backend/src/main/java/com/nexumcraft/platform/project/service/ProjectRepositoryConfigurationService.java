package com.nexumcraft.platform.project.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.domain.ProjectRepositoryConfiguration;
import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.project.repository.ProjectRepositoryConfigurationRepository;
import com.nexumcraft.platform.project.web.ProjectRepositoryRequest;
import com.nexumcraft.platform.project.web.ProjectRepositoryResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 统一处理项目多 Git 仓库的规范化、校验、持久化和旧字段兼容读取。 */
@Service
public class ProjectRepositoryConfigurationService {
    private final ProjectRepositoryConfigurationRepository repository;

    public ProjectRepositoryConfigurationService(ProjectRepositoryConfigurationRepository repository) {
        this.repository = repository;
    }

    /**
     * 将新多仓库请求或旧 source 字段解析为稳定顺序的仓库规格。
     *
     * @param type 项目类型
     * @param source 旧单仓库来源或普通目录来源
     * @param requestedRepositories 新多仓库配置
     * @return 规范化仓库规格
     * @author lvdaxianer@yeah.net
     * @date 2026-12-18
     */
    public List<RepositorySpec> resolve(
            ProjectType type, String source, List<ProjectRepositoryRequest> requestedRepositories) {
        List<ProjectRepositoryRequest> requests = requestedRepositories == null
                ? List.of() : List.copyOf(requestedRepositories);
        if (type != ProjectType.GIT) {
            if (!requests.isEmpty()) throw invalid("repositories", "只有 Git 项目可以配置多个仓库");
            return List.of();
        }
        if (requests.isEmpty()) {
            String legacySource = normalize(source);
            if (legacySource.isEmpty()) throw invalid("source", "Git 项目至少需要一个仓库来源");
            return List.of(new RepositorySpec(
                    legacySource, null, "main", deriveDirectoryName(legacySource)));
        }

        Set<String> sources = new HashSet<>();
        Set<String> directories = new HashSet<>();
        List<RepositorySpec> result = new ArrayList<>();
        for (int index = 0; index < requests.size(); index++) {
            ProjectRepositoryRequest request = requests.get(index);
            String normalizedSource = normalize(request.source());
            if (normalizedSource.isEmpty()) throw invalid("repositories[" + index + "].source", "仓库来源不能为空");
            String directoryName = deriveDirectoryName(normalizedSource);
            if (!sources.add(normalizedSource.toLowerCase(Locale.ROOT))) {
                throw conflict("repositories[" + index + "].source", "仓库来源重复");
            }
            if (!directories.add(directoryName.toLowerCase(Locale.ROOT))) {
                throw conflict("repositories[" + index + "].directoryName", "仓库目标目录重复");
            }
            result.add(new RepositorySpec(
                    normalizedSource, normalizeOptional(request.purpose()), normalizeBranch(request.branch()),
                    directoryName));
        }
        return List.copyOf(result);
    }

    /** 持久化项目的完整仓库配置集合，空集合会清理旧配置。 */
    @Transactional
    public void replace(ProjectConfiguration project, List<RepositorySpec> specifications) {
        repository.deleteByPlatformIdAndProjectId(project.getPlatformId(), project.getId());
        List<ProjectRepositoryConfiguration> configurations = new ArrayList<>();
        for (int index = 0; index < specifications.size(); index++) {
            RepositorySpec specification = specifications.get(index);
            configurations.add(new ProjectRepositoryConfiguration(
                    project.getPlatformId(), project.getId(), specification.source(), specification.purpose(),
                    specification.branch(), specification.directoryName(), index));
        }
        repository.saveAllAndFlush(configurations);
    }

    /** 判断项目是否已经持久化了多仓库配置，供幂等重试保留逐仓库状态。 */
    @Transactional(readOnly = true)
    public boolean hasStoredConfigurations(ProjectConfiguration project) {
        return !repository.findByPlatformIdAndProjectIdOrderBySortOrderAscIdAsc(
                project.getPlatformId(), project.getId()).isEmpty();
    }

    /** 返回项目的仓库配置；历史项目没有子表记录时从 source 字段映射一条。 */
    @Transactional(readOnly = true)
    public List<ProjectRepositoryResponse> responses(ProjectConfiguration project) {
        return responses(project, "main");
    }

    /** 返回项目的仓库配置，并为旧项目保留其历史工作区分支。 */
    @Transactional(readOnly = true)
    public List<ProjectRepositoryResponse> responses(ProjectConfiguration project, String legacyBranch) {
        List<ProjectRepositoryConfiguration> configurations = repository
                .findByPlatformIdAndProjectIdOrderBySortOrderAscIdAsc(project.getPlatformId(), project.getId());
        if (!configurations.isEmpty()) return configurations.stream().map(ProjectRepositoryResponse::from).toList();
        String legacySource = normalize(project.getSource());
        if (project.getType() != ProjectType.GIT || legacySource.isEmpty()) return List.of();
        return List.of(new ProjectRepositoryResponse(
                legacySource, null, normalizeBranch(legacyBranch), deriveDirectoryName(legacySource)));
    }

    /** 从 Git 来源安全派生仓库目录名。 */
    public static String deriveDirectoryName(String source) {
        String value = normalize(source);
        int query = value.indexOf('?');
        int fragment = value.indexOf('#');
        int cut = query < 0 ? fragment : fragment < 0 ? query : Math.min(query, fragment);
        if (cut >= 0) value = value.substring(0, cut);
        while (value.endsWith("/")) value = value.substring(0, value.length() - 1);
        int slash = Math.max(value.lastIndexOf('/'), value.lastIndexOf(':'));
        String directoryName = value.substring(slash + 1);
        if (directoryName.toLowerCase(Locale.ROOT).endsWith(".git")) {
            directoryName = directoryName.substring(0, directoryName.length() - 4);
        }
        if (directoryName.isBlank() || directoryName.equals(".") || directoryName.equals("..")
                || directoryName.contains("/") || directoryName.contains("\\")
                || directoryName.indexOf('\0') >= 0) {
            throw invalid("source", "无法从仓库来源派生安全目录名");
        }
        return directoryName;
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim();
    }

    private String normalizeOptional(String value) {
        String normalized = normalize(value);
        return normalized.isEmpty() ? null : normalized;
    }

    private String normalizeBranch(String value) {
        String normalized = normalize(value);
        return normalized.isEmpty() ? "main" : normalized;
    }

    private static ProjectException invalid(String field, String reason) {
        return new ProjectException(ApiErrorCode.PROJECT_REPOSITORY_INVALID,
                java.util.Map.of("field", field, "reason", reason));
    }

    private ProjectException conflict(String field, String reason) {
        return new ProjectException(ApiErrorCode.PROJECT_REPOSITORY_CONFLICT,
                java.util.Map.of("field", field, "reason", reason));
    }

    /** 经过校验、可直接持久化和准备的 Git 仓库规格。 */
    public record RepositorySpec(String source, String purpose, String branch, String directoryName) {
    }
}
