package com.nexumcraft.platform.common.web;

import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nexumcraft.platform.project.service.ProjectManagementService;
import com.nexumcraft.platform.project.service.ProjectProvisioningService;
import com.nexumcraft.platform.project.web.ProjectController;
import com.nexumcraft.platform.project.web.ProjectCardResponse;
import com.nexumcraft.platform.project.web.ProjectSummaryResponse;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.PageResponse;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * 验证 JSON 成功响应在 Controller 边界统一使用公共响应信封。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
class ApiResponseControllerContractTest {

    /**
     * 验证项目列表成功响应包含统一的 code、message 和 data 顶层字段。
     *
     * @throws Exception 当 MockMvc 请求失败时抛出
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     */
    @Test
    void shouldWrapProjectListInApiResponseEnvelope() throws Exception {
        ProjectManagementService service = mock(ProjectManagementService.class);
        when(service.list(isNull(AuthenticatedUser.class), eq(1), eq(10), eq(""), eq(false)))
                .thenReturn(PageResponse.of(List.<ProjectCardResponse>of(), 1, 10, 0));
        ProjectController controller = new ProjectController(
                service, mock(ProjectProvisioningService.class));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        mockMvc.perform(get("/api/v1/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.message").value("操作成功"))
                .andExpect(jsonPath("$.data.items").isArray())
                .andExpect(jsonPath("$.data.items").isEmpty())
                .andExpect(jsonPath("$.data.page").value(1));
    }

    @Test
    void shouldWrapProjectSummaryInApiResponseEnvelope() throws Exception {
        ProjectManagementService service = mock(ProjectManagementService.class);
        when(service.summary(isNull(AuthenticatedUser.class)))
                .thenReturn(new ProjectSummaryResponse(4, 2));
        ProjectController controller = new ProjectController(
                service, mock(ProjectProvisioningService.class));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        mockMvc.perform(get("/api/v1/projects/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.activeCount").value(4))
                .andExpect(jsonPath("$.data.archivedCount").value(2));
    }
}
