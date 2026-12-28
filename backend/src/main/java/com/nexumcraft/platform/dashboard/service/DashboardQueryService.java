package com.nexumcraft.platform.dashboard.service;

import com.nexumcraft.platform.audit.domain.AuditLog;
import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.project.repository.ProjectRepository;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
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
        long projectCount = actor.isPlatformAdmin()
                ? projectRepository.countByPlatformIdAndDeletedFalse(platformId)
                : projectRepository.countByPlatformIdAndOwnerIdAndDeletedFalse(platformId, actor.id());
        long workspaceCount = actor.isPlatformAdmin()
                ? workspaceRepository.countByPlatformId(platformId)
                : workspaceRepository.countByPlatformIdAndProjectOwnerId(platformId, actor.id());
        long activeTasks = countActiveTasks(actor, platformId);
        return new DashboardStatsResponse(
                projectCount,
                workspaceCount,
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
    private long countActiveTasks(AuthenticatedUser actor, String platformId) {
        return actor.isPlatformAdmin()
                ? taskRepository.countActiveByPlatformIdAndStatuses(platformId, ACTIVE_TASK_STATUSES)
                : taskRepository.countActiveByPlatformIdAndProjectOwnerIdAndStatuses(
                        platformId, actor.id(), ACTIVE_TASK_STATUSES);
    }

    @Transactional(readOnly = true)
    public PageResponse<DashboardProjectResponse> projects(
            AuthenticatedUser actor, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(Math.max(1, pageSize), 100);
        Page<ProjectConfiguration> projects = visibleProjects(actor,
                PageRequest.of(safePage - 1, safeSize));
        List<UUID> projectIds = projects.getContent().stream().map(ProjectConfiguration::getId).toList();
        Map<UUID, Long> workspaceCounts = projectIds.isEmpty()
                ? Map.of()
                : workspaceRepository.countByPlatformIdAndProjectIdInGroupByProjectId(
                        platformId(), projectIds).stream()
                        .collect(Collectors.toMap(
                                count -> count.projectId(), count -> count.count()));
        List<DashboardProjectResponse> items = projects.getContent().stream()
                .map(project -> toProjectResponse(project, workspaceCounts))
                .toList();
        return PageResponse.of(items, safePage, safeSize, projects.getTotalElements());
    }

    @Transactional(readOnly = true)
    public PageResponse<DashboardActivityResponse> activities(
            AuthenticatedUser actor, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(Math.max(1, pageSize), 100);
        Page<AuditLog> activities = visibleActivities(actor,
                PageRequest.of(safePage - 1, safeSize));
        List<DashboardActivityResponse> items = activities.getContent().stream()
                .map(this::toActivityResponse)
                .toList();
        return PageResponse.of(items, safePage, safeSize, activities.getTotalElements());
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

    private String platformId() {
        return platformProperties.getPlatformId();
    }

    private Page<ProjectConfiguration> visibleProjects(AuthenticatedUser actor, PageRequest pageRequest) {
        return actor.isPlatformAdmin()
                ? projectRepository.findByPlatformIdAndDeletedFalseOrderByIdDesc(
                        platformId(), pageRequest)
                : projectRepository.findByPlatformIdAndOwnerIdAndDeletedFalseOrderByIdDesc(
                        platformId(), actor.id(), pageRequest);
    }

    private Page<AuditLog> visibleActivities(AuthenticatedUser actor, PageRequest pageRequest) {
        return actor.isPlatformAdmin()
                ? auditLogRepository.findByPlatformIdOrderByCreatedAtDescIdDesc(
                        platformId(), pageRequest)
                : auditLogRepository.findByPlatformIdAndActorUserIdOrderByCreatedAtDescIdDesc(
                        platformId(), actor.id(), pageRequest);
    }
}
