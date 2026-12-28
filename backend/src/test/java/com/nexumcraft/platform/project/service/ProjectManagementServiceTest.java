package com.nexumcraft.platform.project.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.model.repository.ModelConfigurationRepository;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.project.repository.ProjectArchiveCount;
import com.nexumcraft.platform.project.repository.ProjectRepositoryConfigurationRepository;
import com.nexumcraft.platform.project.repository.ProjectTemplateSnapshotRepository;
import com.nexumcraft.platform.project.web.ProjectCardResponse;
import com.nexumcraft.platform.project.web.ProjectOptionResponse;
import com.nexumcraft.platform.project.web.ProjectSummaryResponse;
import com.nexumcraft.platform.workspace.repository.ProjectWorkspaceCount;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class ProjectManagementServiceTest {
    private static final String PLATFORM_ID = "platform-a";
    private static final UUID OWNER_ID = UUID.randomUUID();

    @Mock
    private PlatformProperties platformProperties;
    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private ModelConfigurationRepository modelRepository;
    @Mock
    private WorkspaceRepository workspaceRepository;
    @Mock
    private ProjectAuditService auditService;
    @Mock
    private ProjectTemplateSnapshotService snapshotService;
    @Mock
    private ProjectTemplateSnapshotRepository templateSnapshotRepository;
    @Mock
    private ProjectRepositoryConfigurationService repositoryConfigurationService;

    private ProjectManagementService service;

    @BeforeEach
    void setUp() {
        when(platformProperties.getPlatformId()).thenReturn(PLATFORM_ID);
        service = new ProjectManagementService(
                platformProperties, projectRepository, modelRepository, workspaceRepository,
                auditService, snapshotService, templateSnapshotRepository,
                repositoryConfigurationService);
    }

    @Test
    void listUsesOneBatchWorkspaceAggregateAndNoDetailReads() {
        ProjectConfiguration first = project("first");
        ProjectConfiguration second = project("second");
        UUID firstId = first.getId();
        UUID secondId = second.getId();
        when(projectRepository.findPageByPlatformIdAndArchived(
                eq(PLATFORM_ID), eq(false), eq(""), any()))
                .thenReturn(new PageImpl<>(List.of(first, second), PageRequest.of(0, 10), 2));
        when(workspaceRepository.countByPlatformIdAndProjectIdInGroupByProjectId(
                eq(PLATFORM_ID), eq(List.of(firstId, secondId))))
                .thenReturn(List.of(
                        new ProjectWorkspaceCount(firstId, 3L),
                        new ProjectWorkspaceCount(secondId, 1L)));

        var result = service.list(admin(), 1, 10, "", false);

        assertThat(result.items()).extracting(ProjectCardResponse::workspaceCount)
                .containsExactly(3, 1);
        verify(workspaceRepository).countByPlatformIdAndProjectIdInGroupByProjectId(
                PLATFORM_ID, List.of(first.getId(), second.getId()));
        verify(modelRepository, never()).findByPlatformIdAndId(any(), any());
        verify(templateSnapshotRepository, never()).findByProjectId(any());
        verify(repositoryConfigurationService, never()).responses(any(), any());
    }

    /**
     * 验证单个项目也使用当前页批量聚合查询，而不是退化为逐项目读取。
     *
     * @author lvdaxianer@yeah.net
     */
    @Test
    void listUsesOneBatchWorkspaceAggregateForSingleProject() {
        ProjectConfiguration project = project("single");
        UUID projectId = project.getId();
        when(projectRepository.findPageByPlatformIdAndArchived(
                eq(PLATFORM_ID), eq(false), eq(""), any()))
                .thenReturn(new PageImpl<>(List.of(project), PageRequest.of(0, 10), 1));
        when(workspaceRepository.countByPlatformIdAndProjectIdInGroupByProjectId(
                eq(PLATFORM_ID), eq(List.of(projectId))))
                .thenReturn(List.of(new ProjectWorkspaceCount(projectId, 2L)));

        var result = service.list(admin(), 1, 10, "", false);

        assertThat(result.items()).extracting(ProjectCardResponse::workspaceCount)
                .containsExactly(2);
        verify(workspaceRepository).countByPlatformIdAndProjectIdInGroupByProjectId(
                eq(PLATFORM_ID), eq(List.of(projectId)));
    }

    @Test
    void listDoesNotQueryAssociationsForAnEmptyPage() {
        when(projectRepository.findPageByPlatformIdAndArchived(
                eq(PLATFORM_ID), eq(false), eq(""), any()))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

        var result = service.list(admin(), 1, 10, "", false);

        assertThat(result.items()).isEmpty();
        verify(workspaceRepository, never()).countByPlatformIdAndProjectIdInGroupByProjectId(any(), anyList());
    }

    @Test
    void summaryReturnsActiveAndArchivedCountsFromOneGroupedQuery() {
        when(projectRepository.countByPlatformIdAndOptionalOwnerGroupedByArchived(any(), any()))
                .thenReturn(List.of(
                        new ProjectArchiveCount(false, 4L),
                        new ProjectArchiveCount(true, 2L)));

        ProjectSummaryResponse summary = service.summary(admin());

        assertThat(summary.activeCount()).isEqualTo(4);
        assertThat(summary.archivedCount()).isEqualTo(2);
        verify(projectRepository).countByPlatformIdAndOptionalOwnerGroupedByArchived(eq(PLATFORM_ID), any());
    }

    @Test
    void optionsReadsOnlyLightweightProjectProjection() {
        UUID projectId = UUID.randomUUID();
        when(projectRepository.findOptionsByPlatformIdAndDeletedFalse(PLATFORM_ID))
                .thenReturn(List.of(new ProjectOptionResponse(projectId, "active", false)));

        var result = service.options(admin());

        assertThat(result).containsExactly(new ProjectOptionResponse(projectId, "active", false));
        verify(projectRepository).findOptionsByPlatformIdAndDeletedFalse(PLATFORM_ID);
        verify(projectRepository, never()).findByPlatformIdAndDeletedFalseOrderByIdDesc(any());
        verify(modelRepository, never()).findByPlatformIdAndId(any(), any());
        verify(templateSnapshotRepository, never()).findByProjectId(any());
    }

    private ProjectConfiguration project(String name) {
        ProjectConfiguration project = mock(ProjectConfiguration.class);
        UUID id = UUID.randomUUID();
        when(project.getId()).thenReturn(id);
        when(project.getName()).thenReturn(name);
        when(project.getDescription()).thenReturn(name + " description");
        when(project.isArchived()).thenReturn(false);
        return project;
    }

    private AuthenticatedUser admin() {
        return new AuthenticatedUser(
                OWNER_ID, PLATFORM_ID, "admin", Set.of("platform-admin"), Set.of("menu:projects"));
    }
}
