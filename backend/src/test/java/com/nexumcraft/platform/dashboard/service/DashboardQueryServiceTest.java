package com.nexumcraft.platform.dashboard.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.audit.domain.AuditLog;
import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.workspace.domain.WorkspaceTaskStatus;
import com.nexumcraft.platform.workspace.repository.ProjectWorkspaceCount;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceTaskRepository;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

/** 验证工作台统计和分区列表都在数据库边界完成聚合与分页。 */
@ExtendWith(MockitoExtension.class)
class DashboardQueryServiceTest {
    private static final String PLATFORM_ID = "test-platform";

    @Mock
    private PlatformProperties platformProperties;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private WorkspaceRepository workspaceRepository;

    @Mock
    private WorkspaceTaskRepository taskRepository;

    @Mock
    private AuditLogRepository auditLogRepository;

    @Test
    void shouldUseBoundedAggregatesForStats() {
        when(platformProperties.getPlatformId()).thenReturn(PLATFORM_ID);
        when(projectRepository.countByPlatformIdAndDeletedFalse(PLATFORM_ID)).thenReturn(4L);
        when(workspaceRepository.countByPlatformId(PLATFORM_ID)).thenReturn(7L);
        when(taskRepository.countActiveByPlatformIdAndStatuses(
                eq(PLATFORM_ID), eq(List.of(WorkspaceTaskStatus.QUEUED, WorkspaceTaskStatus.PROCESSING))))
                .thenReturn(5L);

        DashboardQueryService service = new DashboardQueryService(
                platformProperties, projectRepository, workspaceRepository,
                taskRepository, auditLogRepository);
        var response = service.stats(admin());

        assertEquals(4, response.projectCount());
        assertEquals(7, response.workspaceCount());
        assertEquals(5, response.activeTaskCount());
        verify(taskRepository).countActiveByPlatformIdAndStatuses(
                eq(PLATFORM_ID), eq(List.of(WorkspaceTaskStatus.QUEUED, WorkspaceTaskStatus.PROCESSING)));
        verify(projectRepository, never()).findByPlatformIdAndDeletedFalseOrderByIdDesc(anyString());
        verify(workspaceRepository, never()).findByPlatformIdOrderByIdDesc(anyString());
        verify(taskRepository, never()).findByPlatformIdAndWorkspaceId(anyString(), any());
    }

    @Test
    void shouldPageProjectsAndBatchWorkspaceCountsForCurrentPage() {
        when(platformProperties.getPlatformId()).thenReturn(PLATFORM_ID);
        UUID firstId = UUID.randomUUID();
        UUID secondId = UUID.randomUUID();
        ProjectConfiguration first = project(firstId, "first");
        ProjectConfiguration second = project(secondId, "second");
        PageRequest request = PageRequest.of(1, 2);
        when(projectRepository.findByPlatformIdAndDeletedFalseOrderByIdDesc(PLATFORM_ID, request))
                .thenReturn(new PageImpl<>(List.of(first, second), request, 5));
        when(workspaceRepository.countByPlatformIdAndProjectIdInGroupByProjectId(
                PLATFORM_ID, List.of(firstId, secondId)))
                .thenReturn(List.of(new ProjectWorkspaceCount(firstId, 3L)));

        DashboardQueryService service = new DashboardQueryService(
                platformProperties, projectRepository, workspaceRepository,
                taskRepository, auditLogRepository);
        var response = service.projects(admin(), 2, 2);

        assertEquals(2, response.items().size());
        assertEquals(2, response.page());
        assertEquals(5, response.total());
        assertEquals(3, response.items().get(0).workspaceCount());
        assertEquals(0, response.items().get(1).workspaceCount());
        verify(workspaceRepository).countByPlatformIdAndProjectIdInGroupByProjectId(
                PLATFORM_ID, List.of(firstId, secondId));
    }

    @Test
    void shouldPageActivitiesAtRepositoryBoundary() {
        when(platformProperties.getPlatformId()).thenReturn(PLATFORM_ID);
        UUID activityId = UUID.randomUUID();
        AuditLog activity = mock(AuditLog.class);
        when(activity.getId()).thenReturn(activityId);
        when(activity.getAction()).thenReturn("PROJECT_CREATED");
        when(activity.getTargetType()).thenReturn("PROJECT");
        when(activity.getTargetId()).thenReturn("project-1");
        when(activity.getDetails()).thenReturn("created");
        when(activity.getCreatedAt()).thenReturn(Instant.now());
        PageRequest request = PageRequest.of(2, 1);
        when(auditLogRepository.findByPlatformIdOrderByCreatedAtDescIdDesc(PLATFORM_ID, request))
                .thenReturn(new PageImpl<>(List.of(activity), request, 3));

        DashboardQueryService service = new DashboardQueryService(
                platformProperties, projectRepository, workspaceRepository,
                taskRepository, auditLogRepository);
        var response = service.activities(admin(), 3, 1);

        assertEquals(1, response.items().size());
        assertEquals(3, response.page());
        assertEquals(3, response.total());
        verify(auditLogRepository).findByPlatformIdOrderByCreatedAtDescIdDesc(PLATFORM_ID, request);
    }

    private ProjectConfiguration project(UUID id, String name) {
        ProjectConfiguration project = mock(ProjectConfiguration.class);
        when(project.getId()).thenReturn(id);
        when(project.getName()).thenReturn(name);
        when(project.getType()).thenReturn(ProjectType.BLANK);
        when(project.getUpdatedAt()).thenReturn(Instant.now());
        return project;
    }

    private AuthenticatedUser admin() {
        return new AuthenticatedUser(
                UUID.randomUUID(), PLATFORM_ID, "admin", Set.of("platform-admin"), Set.of());
    }
}
