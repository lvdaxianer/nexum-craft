package com.nexumcraft.platform.audit.service;

import com.nexumcraft.platform.audit.repository.TokenUsageEventRepository;
import com.nexumcraft.platform.audit.web.TokenUsageAuditResponse;
import com.nexumcraft.platform.audit.web.TokenUsagePeriod;
import com.nexumcraft.platform.audit.web.TokenUsageProjectRanking;
import com.nexumcraft.platform.audit.web.TokenUsageQuery;
import com.nexumcraft.platform.audit.web.TokenUsageSummary;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 提供按自然日、月、年查询的当前用户 Token 用量排行。 */
@Service
public class TokenUsageQueryService {
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private final TokenUsageEventRepository repository;
    private final ProjectRepository projectRepository;
    private final WorkspaceRepository workspaceRepository;
    private final Clock clock;

    /** 创建 Token 用量查询服务。 */
    public TokenUsageQueryService(
            TokenUsageEventRepository repository,
            ProjectRepository projectRepository,
            WorkspaceRepository workspaceRepository,
            Clock clock) {
        this.repository = repository;
        this.projectRepository = projectRepository;
        this.workspaceRepository = workspaceRepository;
        this.clock = clock;
    }

    /** 查询当前用户在指定自然时间窗口内的项目排行和个人汇总。 */
    @Transactional(readOnly = true)
    public TokenUsageAuditResponse query(AuthenticatedUser actor, TokenUsageQuery query) {
        validateQuery(actor, query);
        validateProjectAndWorkspace(actor.platformId(), query.projectId(), query.workspaceId());
        Window window = Window.resolve(query.period(), query.anchor(), clock);
        Pageable pageable = PageRequest.of(query.page() - 1, query.pageSize());
        TokenUsageEventRepository.UsageAggregate aggregate = repository.aggregate(
                actor.platformId(), actor.id(), window.from(), window.to(),
                query.projectId(), query.workspaceId());
        var rows = repository.aggregateByProject(
                actor.platformId(), actor.id(), window.from(), window.to(),
                query.projectId(), query.workspaceId(), pageable);
        Map<UUID, String> projectNames = projectNames(actor.platformId(), rows);
        var items = java.util.stream.IntStream.range(0, rows.size())
                .mapToObj(index -> toRanking(
                        rows.get(index), projectNames,
                        (query.page() - 1) * query.pageSize() + index + 1))
                .toList();
        PageResponse<TokenUsageProjectRanking> projects = PageResponse.of(
                items, query.page(), query.pageSize(), repository.countProjects(
                        actor.platformId(), actor.id(), window.from(), window.to(),
                        query.projectId(), query.workspaceId()));
        return new TokenUsageAuditResponse(
                query.period(), BUSINESS_ZONE.getId(), window.from(), window.to(),
                TokenUsageSummary.from(aggregate), projects);
    }

    private void validateQuery(AuthenticatedUser actor, TokenUsageQuery query) {
        if (query.period() == null) {
            throw invalid("period", "统计周期不能为空");
        }
        if (query.page() < 1 || query.pageSize() < 1 || query.pageSize() > 100) {
            throw invalid("page", "分页参数不合法");
        }
        if (query.userId() != null && !query.userId().equals(actor.id())) {
            throw new TokenUsageException(ApiErrorCode.FORBIDDEN,
                    Map.of("userId", "当前版本只能查询当前用户的 Token 用量"));
        }
    }

    private void validateProjectAndWorkspace(String platformId, UUID projectId, UUID workspaceId) {
        ProjectConfiguration project = projectId == null ? null : projectRepository
                .findByPlatformIdAndIdAndDeletedFalse(platformId, projectId)
                .orElseThrow(() -> invalid("projectId", "项目不存在"));
        if (workspaceId == null) {
            return;
        }
        WorkspaceConfiguration workspace = workspaceRepository.findByPlatformIdAndId(platformId, workspaceId)
                .orElseThrow(() -> invalid("workspaceId", "工作区不存在"));
        if (project != null && !project.getId().equals(workspace.getProjectId())) {
            throw invalid("workspaceId", "工作区不属于当前项目");
        }
    }

    private Map<UUID, String> projectNames(
            String platformId, java.util.List<TokenUsageEventRepository.ProjectUsageAggregate> rows) {
        var ids = rows.stream().map(TokenUsageEventRepository.ProjectUsageAggregate::getProjectId).toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return projectRepository.findByPlatformIdAndIdInAndDeletedFalse(platformId, ids).stream()
                .collect(Collectors.toMap(ProjectConfiguration::getId, ProjectConfiguration::getName));
    }

    private TokenUsageProjectRanking toRanking(
            TokenUsageEventRepository.ProjectUsageAggregate row,
            Map<UUID, String> projectNames,
            int rank) {
        TokenUsageSummary summary = TokenUsageSummary.from(row);
        return new TokenUsageProjectRanking(
                rank, row.getProjectId(), projectNames.getOrDefault(row.getProjectId(), "未命名项目"),
                summary.promptTokens(), summary.completionTokens(), summary.contextTokens(),
                summary.totalTokens(), summary.modelCalls(), summary.eventCount());
    }

    private TokenUsageException invalid(String field, String message) {
        return new TokenUsageException(ApiErrorCode.VALIDATION_ERROR, Map.of(field, message));
    }

    private record Window(Instant from, Instant to) {
        private static Window resolve(TokenUsagePeriod period, LocalDate requestedAnchor, Clock clock) {
            LocalDate anchor = requestedAnchor == null
                    ? LocalDate.now(clock.withZone(BUSINESS_ZONE)) : requestedAnchor;
            LocalDate start = switch (period) {
                case DAY -> anchor;
                case MONTH -> anchor.withDayOfMonth(1);
                case YEAR -> anchor.withDayOfYear(1);
            };
            LocalDate end = switch (period) {
                case DAY -> start.plusDays(1);
                case MONTH -> start.plusMonths(1);
                case YEAR -> start.plusYears(1);
            };
            return new Window(start.atStartOfDay(BUSINESS_ZONE).toInstant(),
                    end.atStartOfDay(BUSINESS_ZONE).toInstant());
        }
    }
}
