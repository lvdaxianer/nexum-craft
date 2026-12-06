package com.nexumcraft.platform.common.web;

import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nexumcraft.platform.project.service.ProjectManagementService;
import com.nexumcraft.platform.project.service.ProjectProvisioningService;
import com.nexumcraft.platform.project.web.ProjectController;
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
        when(service.list(isNull())).thenReturn(List.of());
        ProjectController controller = new ProjectController(
                service, mock(ProjectProvisioningService.class));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).build();

        mockMvc.perform(get("/api/v1/projects"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.message").value("操作成功"))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data").isEmpty());
    }
}
