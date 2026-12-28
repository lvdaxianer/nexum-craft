package com.nexumcraft.platform.project.material.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.material.domain.ProjectMaterial;
import com.nexumcraft.platform.project.material.repository.ProjectMaterialRepository;
import com.nexumcraft.platform.project.material.repository.ProjectMaterialVersionRepository;
import com.nexumcraft.platform.project.material.web.ProjectMaterialRequest;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.project.service.ProjectException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProjectMaterialServiceTest {
    private static final UUID PROJECT_ID = UUID.randomUUID();
    private static final UUID MATERIAL_ID = UUID.randomUUID();

    private ProjectMaterialRepository repository;
    private ProjectRepository projectRepository;
    private ProjectMaterialService service;
    private AuthenticatedUser actor;

    @BeforeEach
    void setUp() {
        repository = mock(ProjectMaterialRepository.class);
        projectRepository = mock(ProjectRepository.class);
        service = new ProjectMaterialService(repository, mock(ProjectMaterialVersionRepository.class),
                projectRepository, new ObjectMapper());
        actor = new AuthenticatedUser(UUID.randomUUID(), "test-platform", "alice", Set.of(), Set.of());
        ProjectConfiguration project = mock(ProjectConfiguration.class);
        when(project.isArchived()).thenReturn(false);
        when(projectRepository.findByPlatformIdAndOwnerIdAndIdAndDeletedFalse(
                actor.platformId(), actor.id(), PROJECT_ID)).thenReturn(Optional.of(project));
    }

    @Test
    void rejectsUpdateWhenMaterialVersionIsStale() {
        ProjectMaterial material = mock(ProjectMaterial.class);
        when(material.getLockVersion()).thenReturn(2L);
        when(repository.findByPlatformIdAndProjectIdAndId(
                actor.platformId(), PROJECT_ID, MATERIAL_ID)).thenReturn(Optional.of(material));

        ProjectMaterialRequest request = new ProjectMaterialRequest(
                "退款规则", "内容", null, java.util.List.of(), 1L, true);

        assertThatThrownBy(() -> service.update(actor, PROJECT_ID, MATERIAL_ID, request))
                .isInstanceOf(ProjectException.class)
                .extracting("errorCode")
                .isEqualTo(ApiErrorCode.PROJECT_MATERIAL_VERSION_CONFLICT);
    }

    @Test
    void forwardsNormalizedGroupAndKindFiltersToRepository() {
        when(repository.searchFiltered(org.mockito.ArgumentMatchers.eq(actor.platformId()),
                org.mockito.ArgumentMatchers.eq(PROJECT_ID),
                org.mockito.ArgumentMatchers.eq(com.nexumcraft.platform.project.material.domain.ProjectMaterialStatus.ACTIVE),
                org.mockito.ArgumentMatchers.eq(""), org.mockito.ArgumentMatchers.eq("财务"),
                org.mockito.ArgumentMatchers.eq("pdf"), org.mockito.ArgumentMatchers.any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(java.util.List.of()));

        var result = service.list(actor, PROJECT_ID, null, false, " 财务 ", "PDF", 1, 20);

        org.assertj.core.api.Assertions.assertThat(result.total()).isZero();
        verify(repository).searchFiltered(org.mockito.ArgumentMatchers.eq(actor.platformId()),
                org.mockito.ArgumentMatchers.eq(PROJECT_ID),
                org.mockito.ArgumentMatchers.eq(com.nexumcraft.platform.project.material.domain.ProjectMaterialStatus.ACTIVE),
                org.mockito.ArgumentMatchers.eq(""), org.mockito.ArgumentMatchers.eq("财务"),
                org.mockito.ArgumentMatchers.eq("pdf"), org.mockito.ArgumentMatchers.any(org.springframework.data.domain.Pageable.class));
    }

    @Test
    void pagesAiSearchInDatabaseInsteadOfLoadingAllMaterials() {
        when(repository.findAll(org.mockito.ArgumentMatchers.any(
                org.springframework.data.jpa.domain.Specification.class),
                org.mockito.ArgumentMatchers.any(Pageable.class)))
                .thenReturn(new PageImpl<>(java.util.List.of()));

        var result = service.searchForAi(actor, PROJECT_ID, "接口", " 技术资料 ",
                java.util.List.of("API"), 3, 10);

        assertThat(result.items()).isEmpty();
        assertThat(result.page()).isEqualTo(3);
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(repository).findAll(org.mockito.ArgumentMatchers.any(
                org.springframework.data.jpa.domain.Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(2);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(10);
        verify(repository, org.mockito.Mockito.never()).search(
                org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.eq(Pageable.unpaged()));
    }

    @Test
    void rejectsUnknownMaterialKindFilter() {
        org.assertj.core.api.Assertions.assertThatThrownBy(
                () -> service.list(actor, PROJECT_ID, null, false, null, "exe", 1, 20))
                .isInstanceOf(ProjectException.class)
                .extracting("errorCode").isEqualTo(ApiErrorCode.VALIDATION_ERROR);
    }

    @Test
    void hidesCrossProjectMaterialWhenProjectIsNotVisible() {
        UUID otherProjectId = UUID.randomUUID();
        when(projectRepository.findByPlatformIdAndOwnerIdAndIdAndDeletedFalse(
                actor.platformId(), actor.id(), otherProjectId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.list(actor, otherProjectId, "", false, 1, 20))
                .isInstanceOf(ProjectException.class)
                .extracting("errorCode")
                .isEqualTo(ApiErrorCode.NOT_FOUND);
    }

    @Test
    void rejectsWriteWhenProjectIsArchived() {
        ProjectConfiguration archivedProject = mockArchivedProject();
        when(projectRepository.findByPlatformIdAndOwnerIdAndIdAndDeletedFalse(
                actor.platformId(), actor.id(), PROJECT_ID)).thenReturn(Optional.of(archivedProject));

        assertThatThrownBy(() -> service.create(actor, PROJECT_ID,
                new com.nexumcraft.platform.project.material.web.ProjectMaterialCreateRequest(
                        "退款规则", "内容", null, java.util.List.of(), true)))
                .isInstanceOf(ProjectException.class)
                .extracting("errorCode")
                .isEqualTo(ApiErrorCode.PROJECT_ARCHIVED);
    }

    @Test
    void forwardsCurrentVersionToLifecycleMutation() {
        ProjectMaterial material = mock(ProjectMaterial.class);
        when(material.getLockVersion()).thenReturn(3L);
        when(material.getTagsJson()).thenReturn("[]");
        when(material.getId()).thenReturn(MATERIAL_ID);
        when(material.getProjectId()).thenReturn(PROJECT_ID);
        when(material.getTitle()).thenReturn("退款规则");
        when(material.getContent()).thenReturn("内容");
        when(material.getStatus()).thenReturn(
                com.nexumcraft.platform.project.material.domain.ProjectMaterialStatus.DEPRECATED);
        when(material.isAiSearchable()).thenReturn(true);
        when(material.getCurrentVersion()).thenReturn(1);
        when(repository.findByPlatformIdAndProjectIdAndId(
                actor.platformId(), PROJECT_ID, MATERIAL_ID)).thenReturn(Optional.of(material));
        when(repository.saveAndFlush(material)).thenReturn(material);

        service.deprecate(actor, PROJECT_ID, MATERIAL_ID, 3L);

        verify(material).deprecate();
        verify(repository).saveAndFlush(material);
    }

    @Test
    void rejectsAiReadForDeprecatedMaterial() {
        ProjectMaterial material = readableMaterial();
        when(material.getStatus()).thenReturn(
                com.nexumcraft.platform.project.material.domain.ProjectMaterialStatus.DEPRECATED);
        when(repository.findByPlatformIdAndProjectIdAndId(
                actor.platformId(), PROJECT_ID, MATERIAL_ID)).thenReturn(Optional.of(material));

        assertThatThrownBy(() -> service.readForAi(actor, PROJECT_ID, MATERIAL_ID))
                .isInstanceOf(ProjectException.class)
                .extracting("errorCode")
                .isEqualTo(ApiErrorCode.PROJECT_MATERIAL_INVALID_STATE);
    }

    @Test
    void rejectsAiReadWhenMaterialOptedOutOfSearch() {
        ProjectMaterial material = readableMaterial();
        when(material.isAiSearchable()).thenReturn(false);
        when(repository.findByPlatformIdAndProjectIdAndId(
                actor.platformId(), PROJECT_ID, MATERIAL_ID)).thenReturn(Optional.of(material));

        assertThatThrownBy(() -> service.readForAi(actor, PROJECT_ID, MATERIAL_ID))
                .isInstanceOf(ProjectException.class)
                .extracting("errorCode")
                .isEqualTo(ApiErrorCode.PROJECT_MATERIAL_INVALID_STATE);
    }

    private ProjectConfiguration mockArchivedProject() {
        ProjectConfiguration project = mock(ProjectConfiguration.class);
        when(project.isArchived()).thenReturn(true);
        return project;
    }

    private ProjectMaterial readableMaterial() {
        ProjectMaterial material = mock(ProjectMaterial.class);
        when(material.getStatus()).thenReturn(
                com.nexumcraft.platform.project.material.domain.ProjectMaterialStatus.ACTIVE);
        when(material.isAiSearchable()).thenReturn(true);
        return material;
    }
}
