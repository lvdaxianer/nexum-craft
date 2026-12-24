package com.nexumcraft.platform.project.material.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.project.material.service.ProjectMaterialService;
import com.nexumcraft.platform.project.material.service.ProjectMaterialAiAccessService;
import com.nexumcraft.platform.project.material.web.ProjectMaterialSearchResponse;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.project.service.ProjectException;

class ProjectMaterialControllerTest {
    private final ProjectMaterialService service = mock(ProjectMaterialService.class);
    private final ProjectMaterialAiAccessService aiAccessService = mock(ProjectMaterialAiAccessService.class);
    private final ProjectMaterialController controller = new ProjectMaterialController(service, aiAccessService);
    private final AuthenticatedUser actor = new AuthenticatedUser(
            UUID.randomUUID(), "test-platform", "alice", Set.of(), Set.of());
    private final UUID projectId = UUID.randomUUID();

    @Test
    void forwardsListFiltersAndPaginationToService() {
        PageResponse<ProjectMaterialSummaryResponse> response = PageResponse.of(List.of(), 2, 10, 0);
        when(service.list(actor, projectId, "退款", false, 2, 10)).thenReturn(response);

        var actual = controller.list(actor, projectId, "退款", false, 2, 10);

        assertThat(actual.data()).isEqualTo(response);
        verify(service).list(actor, projectId, "退款", false, 2, 10);
    }

    @Test
    void createsMaterialWithCreatedStatus() {
        ProjectMaterialResponse response = mock(ProjectMaterialResponse.class);
        when(service.create(eq(actor), eq(projectId), any(ProjectMaterialCreateRequest.class)))
                .thenReturn(response);

        var actual = controller.create(actor, projectId,
                new ProjectMaterialCreateRequest("退款规则", "内容", null, List.of("需求"), true));

        assertThat(actual.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(actual.getBody().data()).isSameAs(response);
    }

    @Test
    void forwardsDeprecateAndRestoreVersionChecks() {
        ProjectMaterialResponse response = mock(ProjectMaterialResponse.class);
        when(service.deprecate(actor, projectId, UUID.fromString("00000000-0000-0000-0000-000000000001"), 4L))
                .thenReturn(response);
        when(service.restore(actor, projectId, UUID.fromString("00000000-0000-0000-0000-000000000001"), 4L))
                .thenReturn(response);

        var materialId = UUID.fromString("00000000-0000-0000-0000-000000000001");
        assertThat(controller.deprecate(actor, projectId, materialId, 4L).data()).isSameAs(response);
        assertThat(controller.restore(actor, projectId, materialId, 4L).data()).isSameAs(response);
        verify(service).deprecate(actor, projectId, materialId, 4L);
        verify(service).restore(actor, projectId, materialId, 4L);
    }

    @Test
    void uploadsMarkdownAndUsesFilenameAsTitle() {
        ProjectMaterialResponse response = mock(ProjectMaterialResponse.class);
        when(service.create(eq(actor), eq(projectId), any(ProjectMaterialCreateRequest.class)))
                .thenReturn(response);
        MultipartFile file = new MockMultipartFile(
                "file", "退款规则.md", "text/markdown", "# 退款\n正文".getBytes());

        var actual = controller.upload(actor, projectId, file, "产品", "规则,退款,规则");

        assertThat(actual.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(actual.getBody().data()).isSameAs(response);
        var request = org.mockito.ArgumentCaptor.forClass(ProjectMaterialCreateRequest.class);
        verify(service).create(eq(actor), eq(projectId), request.capture());
        assertThat(request.getValue().title()).isEqualTo("退款规则");
        assertThat(request.getValue().tags()).containsExactly("规则", "退款");
    }

    @Test
    void rejectsUnsupportedAndOversizedUploadsBeforeServiceCall() {
        MultipartFile unsupported = new MockMultipartFile(
                "file", "规则.pdf", "application/pdf", "pdf".getBytes());
        assertThatThrownBy(() -> controller.upload(actor, projectId, unsupported, null, null))
                .isInstanceOf(ProjectException.class)
                .extracting("errorCode")
                .isEqualTo(ApiErrorCode.PROJECT_MATERIAL_UPLOAD_INVALID);

        MultipartFile oversized = new MockMultipartFile(
                "file", "规则.md", "text/markdown", new byte[200_001]);
        assertThatThrownBy(() -> controller.upload(actor, projectId, oversized, null, null))
                .isInstanceOf(ProjectException.class)
                .extracting("errorCode")
                .isEqualTo(ApiErrorCode.PROJECT_MATERIAL_UPLOAD_INVALID);
    }

    @Test
    void exposesScopedAiSearchAndReadOperations() {
        UUID materialId = UUID.fromString("00000000-0000-0000-0000-000000000001");
        PageResponse<ProjectMaterialSearchResponse> search = PageResponse.of(List.of(), 1, 10, 0);
        ProjectMaterialResponse response = mock(ProjectMaterialResponse.class);
        when(aiAccessService.search(actor, projectId, "接口", "技术资料", List.of("API"), 1, 10))
                .thenReturn(search);
        when(aiAccessService.read(actor, projectId, materialId)).thenReturn(response);

        assertThat(controller.aiSearch(actor, projectId, "接口", "技术资料", List.of("API"), 1, 10).data())
                .isSameAs(search);
        assertThat(controller.aiRead(actor, projectId, materialId).data()).isSameAs(response);
        verify(aiAccessService).search(actor, projectId, "接口", "技术资料", List.of("API"), 1, 10);
        verify(aiAccessService).read(actor, projectId, materialId);
    }
}
