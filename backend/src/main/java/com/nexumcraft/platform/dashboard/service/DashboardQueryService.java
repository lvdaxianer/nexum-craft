package com.nexumcraft.platform.dashboard.service;

import com.nexumcraft.platform.audit.domain.AuditLog;
import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceTaskStatus;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceTaskRepository;
import com.nexumcraft.platform.dashboard.web.DashboardActivityResponse;
import com.nexumcraft.platform.dashboard.web.DashboardProjectResponse;
import com.nexumcraft.platform.dashboard.web.DashboardStatsResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 工作台查询聚合服务，只读取当前私有化平台的数据。 */
@Service
public class DashboardQueryService {
    private static final List<WorkspaceTaskStatus> ACTIVE_TASK_STATUSES =
            List.of(WorkspaceTaskStatus.QUEUED, WorkspaceTaskStatus.PROCESSING);
    private static final String ACCENT_GIT = "#6ee7b7";
    private static final String ACCENT_FOLDER = "#93c5fd";
    private static final String ACCENT_BLANK = "#f9a8d4";

    private final PlatformProperties platformProperties;
    private final ProjectRepository projectRepository;
    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceTaskRepository taskRepository;
    private final AuditLogRepository auditLogRepository;

    public DashboardQueryService(
            PlatformProperties platformProperties,
            ProjectRepository projectRepository,
            WorkspaceRepository workspaceRepository,
            WorkspaceTaskRepository taskRepository,
            AuditLogRepository auditLogRepository) {
        this.platformProperties = platformProperties;
        this.projectRepository = projectRepository;
        this.workspaceRepository = workspaceRepository;
        this.taskRepository = taskRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional(readOnly = true)
    public DashboardStatsResponse stats(AuthenticatedUser actor) {
        String platformId = platformId();
        List<WorkspaceConfiguration> workspaces = visibleWorkspaces(actor);
        long activeTasks = countActiveTasks(platformId, workspaces);
        return new DashboardStatsResponse(
                visibleProjects(actor).size(),
                workspaces.size(),
                activeTasks);
    }

    /**
     * 批量读取可见工作区的运行中任务并在内存中汇总。
     *
     * @param platformId 平台标识
     * @param workspaces 当前用户可见的工作区
     * @return 运行中任务数量
     * @author lvdaxianer@yeah.net
     * @date 2026-12-28
     */
    private long countActiveTasks(String platformId, List<WorkspaceConfiguration> workspaces) {
        List<UUID> workspaceIds = workspaces.stream()
                .map(WorkspaceConfiguration::getId)
                .toList();
        // 没有可见工作区时直接返回，避免向数据库发出无意义的 IN 查询。
        if (workspaceIds.isEmpty()) {
            return 0L;
        }
        return taskRepository.findActiveTaskCountsByPlatformIdAndWorkspaceIdIn(
                        platformId, workspaceIds, ACTIVE_TASK_STATUSES).stream()
                .mapToLong(WorkspaceTaskRepository.ActiveTaskCount::getActiveCount)
                .sum();
    }

    @Transactional(readOnly = true)
    public PageResponse<DashboardProjectResponse> projects(
            AuthenticatedUser actor, int page, int pageSize) {
        List<WorkspaceConfiguration> workspaces = visibleWorkspaces(actor);
        Map<UUID, Long> workspaceCounts = workspaces.stream()
                .collect(Collectors.groupingBy(WorkspaceConfiguration::getProjectId, Collectors.counting()));
        List<DashboardProjectResponse> items = visibleProjects(actor).stream()
                .map(project -> toProjectResponse(project, workspaceCounts))
                .toList();
        return PageResponse.of(slice(items, page, pageSize), page, pageSize, items.size());
    }

    @Transactional(readOnly = true)
    public PageResponse<DashboardActivityResponse> activities(
            AuthenticatedUser actor, int page, int pageSize) {
        List<DashboardActivityResponse> items = visibleActivities(actor).stream()
                .map(this::toActivityResponse)
                .toList();
        return PageResponse.of(slice(items, page, pageSize), page, pageSize, items.size());
    }

    private DashboardProjectResponse toProjectResponse(
            ProjectConfiguration project, Map<UUID, Long> workspaceCounts) {
        return new DashboardProjectResponse(
                project.getId(),
                project.getName(),
                project.getType(),
                workspaceCounts.getOrDefault(project.getId(), 0L).intValue(),
                project.getUpdatedAt(),
                accent(project.getType()));
    }

    private DashboardActivityResponse toActivityResponse(AuditLog log) {
        String action = log.getAction() == null ? "" : log.getAction().toUpperCase();
        String title = titleFor(action);
        String detail = detailFor(log);
        String tone = action.contains("SNAPSHOT") || action.contains("CREATED")
                ? "accent"
                : action.contains("TASK") || action.contains("COMPLETED") ? "blue" : "muted";
        return new DashboardActivityResponse(
                log.getId(), title, detail, relativeTime(log.getCreatedAt()), tone);
    }

    private String titleFor(String action) {
        if (action.contains("SNAPSHOT") && action.contains("CREATED")) return "工作区快照已创建";
        if (action.contains("TASK") && action.contains("COMPLETED")) return "Agent 任务已完成";
        if (action.contains("SKILL") && (action.contains("REFERENCE") || action.contains("REFER"))) {
            return "Skill 已被项目引用";
        }
        if (action.contains("WORKSPACE") && action.contains("CREATED")) return "工作区已创建";
        if (action.contains("PROJECT") && action.contains("CREATED")) return "项目已创建";
        return "平台活动已记录";
    }

    private String detailFor(AuditLog log) {
        String targetType = log.getTargetType() == null ? "资源" : log.getTargetType();
        String targetId = log.getTargetId() == null ? "" : log.getTargetId();
        String details = log.getDetails() == null ? "" : log.getDetails().trim();
        String target = targetId.isBlank() ? targetType : targetType + " / " + targetId;
        return details.isBlank() ? target : target + " · " + details;
    }

    private String relativeTime(Instant createdAt) {
        if (createdAt == null) return "刚刚";
        Duration elapsed = Duration.between(createdAt, Instant.now());
        if (elapsed.isNegative() || elapsed.toSeconds() < 60) return "刚刚";
        if (elapsed.toMinutes() < 60) return elapsed.toMinutes() + " 分钟前";
        if (elapsed.toHours() < 24) return elapsed.toHours() + " 小时前";
        if (elapsed.toDays() < 30) return elapsed.toDays() + " 天前";
        return "较早前";
    }

    private String accent(ProjectType type) {
        return switch (type) {
            case GIT -> ACCENT_GIT;
            case FOLDER -> ACCENT_FOLDER;
            case BLANK -> ACCENT_BLANK;
        };
    }

    private <T> List<T> slice(List<T> items, int page, int pageSize) {
        long offset = (long) (page - 1) * pageSize;
        if (offset >= items.size()) return List.of();
        int from = (int) offset;
        int to = Math.min(from + pageSize, items.size());
        return items.subList(from, to);
    }

    private String platformId() {
        return platformProperties.getPlatformId();
    }

    private List<ProjectConfiguration> visibleProjects(AuthenticatedUser actor) {
        return actor.isPlatformAdmin()
                ? projectRepository.findByPlatformIdAndDeletedFalseOrderByIdDesc(platformId())
                : projectRepository.findByPlatformIdAndOwnerIdAndDeletedFalseOrderByIdDesc(
                        platformId(), actor.id());
    }

    private List<WorkspaceConfiguration> visibleWorkspaces(AuthenticatedUser actor) {
        return actor.isPlatformAdmin()
                ? workspaceRepository.findByPlatformIdOrderByIdDesc(platformId())
                : workspaceRepository.findByPlatformIdAndProjectOwnerIdOrderByIdDesc(
                        platformId(), actor.id());
    }

    private List<AuditLog> visibleActivities(AuthenticatedUser actor) {
        return actor.isPlatformAdmin()
                ? auditLogRepository.findByPlatformIdOrderByCreatedAtDescIdDesc(platformId())
                : auditLogRepository.findByPlatformIdAndActorUserIdOrderByCreatedAtDescIdDesc(
                        platformId(), actor.id());
    }
}
