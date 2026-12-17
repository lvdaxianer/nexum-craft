package com.nexumcraft.platform.session.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.auth.service.AuthService;
import com.nexumcraft.platform.auth.security.SecurityErrorResponseWriter;
import com.nexumcraft.platform.audit.service.AuditLogWriter;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.common.web.GlobalExceptionHandler;
import com.nexumcraft.platform.session.service.ConversationTagService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** 验证标签创建和绑定路由的 HTTP 契约。 */
@WebMvcTest(ConversationTagController.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@Import(GlobalExceptionHandler.class)
class ConversationTagControllerContractTest {
    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ConversationTagService service;

    @MockBean
    private AuthService authService;

    @MockBean
    private PlatformProperties platformProperties;

    @MockBean
    private SecurityErrorResponseWriter securityErrorResponseWriter;

    @MockBean
    private AuditLogWriter auditLogWriter;

    @Test
    void createsTagAndReturnsResourceEnvelope() throws Exception {
        when(service.create(any(), any()))
                .thenReturn(new ConversationTagResponse(TestIds.id(41L), "重点", "#13a866"));

        mockMvc.perform(post("/api/v1/session-tags")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"重点\",\"color\":\"#13a866\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(TestIds.id(41L).toString()))
                .andExpect(jsonPath("$.data.name").value("重点"));
    }

    @Test
    void removesTagBindingWithoutRequestBody() throws Exception {
        mockMvc.perform(delete("/api/v1/session-tags/sessions/{sessionId}/tags/{tagId}",
                        TestIds.id(51L), TestIds.id(52L)))
                .andExpect(status().isNoContent());

        verify(service).removeFromSession(any(), org.mockito.ArgumentMatchers.eq(TestIds.id(51L)),
                org.mockito.ArgumentMatchers.eq(TestIds.id(52L)));
    }
}
