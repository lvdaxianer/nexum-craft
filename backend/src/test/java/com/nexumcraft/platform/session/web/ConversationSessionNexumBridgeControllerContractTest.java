package com.nexumcraft.platform.session.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.auth.service.AuthService;
import com.nexumcraft.platform.auth.security.SecurityErrorResponseWriter;
import com.nexumcraft.platform.audit.service.AuditLogWriter;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.common.web.GlobalExceptionHandler;
import com.nexumcraft.platform.session.service.ConversationSessionNexumBridgeService;
import com.nexumcraft.platform.session.service.ConversationSessionException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.UUID;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** 验证独立会话同源代理的路由和完整 Runtime 子路径透传。 */
@WebMvcTest(ConversationSessionNexumBridgeController.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@Import(GlobalExceptionHandler.class)
class ConversationSessionNexumBridgeControllerContractTest {
    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ConversationSessionNexumBridgeService service;

    @MockBean
    private AuthService authService;

    @MockBean
    private PlatformProperties platformProperties;

    @MockBean
    private SecurityErrorResponseWriter securityErrorResponseWriter;

    @MockBean
    private AuditLogWriter auditLogWriter;

    @Test
    void routesRuntimeSubpathThroughTheSessionBoundary() throws Exception {
        UUID sessionId = TestIds.id(51L);

        mockMvc.perform(get("/api/v1/sessions/{id}/nexum/api/nexum/session/runtime-1/state", sessionId))
                .andExpect(status().isOk());

        verify(service).proxy(any(), eq(sessionId),
                eq("/api/nexum/session/runtime-1/state"),
                any(HttpServletRequest.class), any(HttpServletResponse.class));
    }

    /** Runtime bridge 错误应返回稳定错误码和 traceId，且不泄露下游正文。 */
    @Test
    void returnsSanitizedUnavailableResponseWithTraceId() throws Exception {
        UUID sessionId = TestIds.id(52L);
        when(service.proxy(any(), eq(sessionId), any(), any(), any()))
                .thenThrow(new ConversationSessionException(
                        com.nexumcraft.platform.common.api.ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE,
                        Map.of("reason", "Nexum Runtime 下游认证失败")));

        mockMvc.perform(get("/api/v1/sessions/{id}/nexum/api/nexum/session/runtime-1/state", sessionId))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.errorCode").value("DELIVERY_NEXUM_UNAVAILABLE"))
                .andExpect(jsonPath("$.traceId").isNotEmpty())
                .andExpect(content().string(not(containsString("runtime-secret"))));
    }
}
