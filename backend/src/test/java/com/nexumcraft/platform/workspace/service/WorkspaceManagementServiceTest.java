package com.nexumcraft.platform.workspace.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceSnapshotRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceTaskRepository;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

@ExtendWith(MockitoExtension.class)
class WorkspaceManagementServiceTest {
    private static final String PLATFORM_ID = "platform-a";
    private static final UUID OWNER_ID = UUID.randomUUID();

    @Mock
    private PlatformProperties platformProperties;
    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private WorkspaceRepository workspaceRepository;
    @Mock
    private WorkspaceTaskRepository taskRepository;
    @Mock
    private WorkspaceSnapshotRepository snapshotRepository;
    @Mock
    private WorkspaceAuditService auditService;
    @Mock
    private WorkspaceAccessPolicy accessPolicy;
    @Mock
    private GitBranchService gitBranchService;

    private WorkspaceManagementService service;

    @BeforeEach
    void setUp() {
        when(platformProperties.getPlatformId()).thenReturn(PLATFORM_ID);
        service = new WorkspaceManagementService(
                platformProperties, projectRepository, workspaceRepository, taskRepository,
                snapshotRepository, auditService, accessPolicy, gitBranchService);
    }

    @Test
    void pagedListBatchLoadsProjectsAndOmitsWorkspaceDetails() {
        UUID projectId = UUID.randomUUID();
        WorkspaceConfiguration workspace = workspace("first", projectId);
        ProjectConfiguration project = mock(ProjectConfiguration.class);
        when(project.getId()).thenReturn(projectId);
        when(project.getName()).thenReturn("项目");
        when(workspaceRepository.findByPlatformId(eq(PLATFORM_ID), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(workspace), PageRequest.of(0, 20), 1));
        when(projectRepository.findByPlatformIdAndIdInAndDeletedFalse(eq(PLATFORM_ID), anyList()))
                .thenReturn(List.of(project));

        var result = service.list(admin(), null, 1, 20);

        Assertions.assertThat(result.items()).hasSize(1);
        Assertions.assertThat(result.items().getFirst().projectName()).isEqualTo("项目");
        verify(projectRepository).findByPlatformIdAndIdInAndDeletedFalse(eq(PLATFORM_ID), anyList());
        verify(taskRepository, never()).findByPlatformIdAndWorkspaceIdAndTaskKey(any(), any(), any());
    }

    @Test
    void snapshotListUsesBoundedRecentQuery() {
        UUID workspaceId = UUID.randomUUID();
        WorkspaceConfiguration workspace = mock(WorkspaceConfiguration.class);
        when(accessPolicy.requireWorkspace(any(), eq(workspaceId))).thenReturn(workspace);
        when(snapshotRepository.findTop100ByPlatformIdAndWorkspaceIdOrderByIdDesc(
                PLATFORM_ID, workspaceId)).thenReturn(List.of());

        var result = service.listSnapshots(admin(), workspaceId);

        Assertions.assertThat(result).isEmpty();
        verify(snapshotRepository).findTop100ByPlatformIdAndWorkspaceIdOrderByIdDesc(
                PLATFORM_ID, workspaceId);
    }

    private WorkspaceConfiguration workspace(String name, UUID projectId) {
        WorkspaceConfiguration workspace = mock(WorkspaceConfiguration.class);
        when(workspace.getId()).thenReturn(UUID.randomUUID());
        when(workspace.getProjectId()).thenReturn(projectId);
        when(workspace.getName()).thenReturn(name);
        return workspace;
    }

    private AuthenticatedUser admin() {
        return new AuthenticatedUser(
                OWNER_ID, PLATFORM_ID, "admin", Set.of("platform-admin"), Set.of("menu:workspaces"));
    }
}
