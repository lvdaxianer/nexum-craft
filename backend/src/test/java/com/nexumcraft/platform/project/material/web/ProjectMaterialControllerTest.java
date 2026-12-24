package com.nexumcraft.platform.project.material.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.project.material.service.ProjectMaterialService;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class ProjectMaterialControllerTest {
    private final ProjectMaterialService service = mock(ProjectMaterialService.class);
    private final ProjectMaterialController controller = new ProjectMaterialController(service);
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
}
