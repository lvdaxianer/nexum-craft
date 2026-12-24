package com.nexumcraft.platform.project.material.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.project.material.web.ProjectMaterialResponse;
import com.nexumcraft.platform.project.material.web.ProjectMaterialSearchResponse;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** 验证 AI 资料访问边界只转发受控的项目范围参数。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-24
 */
class ProjectMaterialAiAccessServiceTest {
    private final ProjectMaterialService materialService = mock(ProjectMaterialService.class);
    private final ProjectMaterialAiAccessService aiService = new ProjectMaterialAiAccessService(materialService);
    private final AuthenticatedUser actor = new AuthenticatedUser(
            UUID.randomUUID(), "platform-ai", "agent-user", Set.of(), Set.of());
    private final UUID projectId = UUID.randomUUID();
    private final UUID materialId = UUID.randomUUID();

    @Test
    void forwardsScopedSearchWithBoundedPageInputs() {
        PageResponse<ProjectMaterialSearchResponse> expected = PageResponse.of(List.of(), 1, 10, 0);
        when(materialService.searchForAi(actor, projectId, "接口", "技术资料", List.of("API"), 1, 10))
                .thenReturn(expected);

        PageResponse<ProjectMaterialSearchResponse> actual = aiService.search(
                actor, projectId, "接口", "技术资料", List.of("API"), 1, 10);

        assertThat(actual).isSameAs(expected);
        verify(materialService).searchForAi(actor, projectId, "接口", "技术资料", List.of("API"), 1, 10);
    }

    @Test
    void forwardsReadThroughTheNormalStatusGate() {
        ProjectMaterialResponse expected = mock(ProjectMaterialResponse.class);
        when(materialService.readForAi(actor, projectId, materialId)).thenReturn(expected);

        assertThat(aiService.read(actor, projectId, materialId)).isSameAs(expected);
        verify(materialService).readForAi(actor, projectId, materialId);
    }
}
