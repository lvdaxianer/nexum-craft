package com.nexumcraft.platform.dashboard.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceTaskStatus;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceTaskRepository;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** 验证工作台统计服务使用批量任务查询，而不是按工作区循环访问数据库。 */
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

    /** 统计多个工作区时不得逐个调用任务 Repository。 */
    @Test
    void shouldNotQueryTasksOneWorkspaceAtATime() {
        when(platformProperties.getPlatformId()).thenReturn(PLATFORM_ID);
        UUID firstId = UUID.randomUUID();
        UUID secondId = UUID.randomUUID();
        WorkspaceConfiguration first = workspace(firstId);
        WorkspaceConfiguration second = workspace(secondId);
        when(workspaceRepository.findByPlatformIdOrderByIdDesc(PLATFORM_ID))
                .thenReturn(List.of(first, second));
        when(projectRepository.findByPlatformIdAndDeletedFalseOrderByIdDesc(PLATFORM_ID))
                .thenReturn(List.<ProjectConfiguration>of());
        WorkspaceTaskRepository.ActiveTaskCount firstCount = taskCount(2L);
        WorkspaceTaskRepository.ActiveTaskCount secondCount = taskCount(3L);
        when(taskRepository.findActiveTaskCountsByPlatformIdAndWorkspaceIdIn(
                eq(PLATFORM_ID), eq(List.of(firstId, secondId)),
                eq(List.of(WorkspaceTaskStatus.QUEUED, WorkspaceTaskStatus.PROCESSING))))
                .thenReturn(List.of(firstCount, secondCount));

        DashboardQueryService service = new DashboardQueryService(
                platformProperties, projectRepository, workspaceRepository,
                taskRepository, auditLogRepository);
        var response = service.stats(admin());

        assertEquals(5, response.activeTaskCount());
        verify(taskRepository).findActiveTaskCountsByPlatformIdAndWorkspaceIdIn(
                eq(PLATFORM_ID), eq(List.of(firstId, secondId)),
                eq(List.of(WorkspaceTaskStatus.QUEUED, WorkspaceTaskStatus.PROCESSING)));
        verify(taskRepository, never()).findByPlatformIdAndWorkspaceId(anyString(), any());
    }

    private WorkspaceTaskRepository.ActiveTaskCount taskCount(long count) {
        WorkspaceTaskRepository.ActiveTaskCount projection = mock(WorkspaceTaskRepository.ActiveTaskCount.class);
        when(projection.getActiveCount()).thenReturn(count);
        return projection;
    }

    private AuthenticatedUser admin() {
        return new AuthenticatedUser(
                UUID.randomUUID(), PLATFORM_ID, "admin", Set.of("platform-admin"), Set.of());
    }

    private WorkspaceConfiguration workspace(UUID id) {
        WorkspaceConfiguration workspace = mock(WorkspaceConfiguration.class);
        when(workspace.getId()).thenReturn(id);
        return workspace;
    }
}
