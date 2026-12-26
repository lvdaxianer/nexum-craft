package com.nexumcraft.platform.session.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.auth.security.SecurityErrorResponseWriter;
import com.nexumcraft.platform.auth.service.AuthService;
import com.nexumcraft.platform.audit.service.AuditLogWriter;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.common.web.GlobalExceptionHandler;
import com.nexumcraft.platform.project.domain.ProjectScenario;
import com.nexumcraft.platform.project.web.ProjectRepositoryResponse;
import com.nexumcraft.platform.session.domain.SessionBinding;
import com.nexumcraft.platform.session.service.SessionBindingService;
import com.nexumcraft.platform.session.service.WorkspacePersonalSkillSyncService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** 验证工作区会话恢复路由存在并返回更新后的活动状态。 */
@WebMvcTest(SessionBindingController.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@Import(GlobalExceptionHandler.class)
class SessionBindingControllerContractTest {
    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private SessionBindingService bindingService;

    @MockBean
    private WorkspacePersonalSkillSyncService personalSkillSyncService;

    @MockBean
    private AuthService authService;

    @MockBean
    private PlatformProperties platformProperties;

    @MockBean
    private SecurityErrorResponseWriter securityErrorResponseWriter;

    @MockBean
    private AuditLogWriter auditLogWriter;

    @Test
    void restoresArchivedWorkspaceSessionBinding() throws Exception {
        SessionBinding binding = new SessionBinding(
                "platform", TestIds.id(1L), TestIds.id(2L), ProjectScenario.QA,
                "session-1", TestIds.id(3L), TestIds.id(4L), "{}", 7L);
        binding.archive();
        binding.markActive();
        when(bindingService.restore(any(), eq(TestIds.id(2L)))).thenReturn(binding);
        when(bindingService.repositories(any(), eq(TestIds.id(2L))))
                .thenReturn(List.<ProjectRepositoryResponse>of());

        mockMvc.perform(post("/api/v1/workspaces/{workspaceId}/session/restore", TestIds.id(2L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.workspaceId").value(TestIds.id(2L).toString()));

        verify(bindingService).restore(any(), eq(TestIds.id(2L)));
    }

    @Test
    void syncsWorkspacePersonalSkillsThroughSessionBindingRoute() throws Exception {
        when(personalSkillSyncService.sync(any(), eq(TestIds.id(2L))))
                .thenReturn(new WorkspacePersonalSkillSyncResponse(TestIds.id(2L), "fingerprint-1", true));

        mockMvc.perform(post("/api/v1/workspaces/{workspaceId}/session/personal-skills/sync", TestIds.id(2L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.workspaceId").value(TestIds.id(2L).toString()))
                .andExpect(jsonPath("$.data.changed").value(true));

        verify(personalSkillSyncService).sync(any(), eq(TestIds.id(2L)));
    }
}
