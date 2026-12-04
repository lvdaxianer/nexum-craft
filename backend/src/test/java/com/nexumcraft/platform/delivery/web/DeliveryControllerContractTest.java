package com.nexumcraft.platform.delivery.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nexumcraft.platform.delivery.domain.DeliveryMaterial;
import com.nexumcraft.platform.delivery.domain.DeliveryRound;
import com.nexumcraft.platform.delivery.domain.DeliveryStage;
import com.nexumcraft.platform.delivery.service.DeliveryExecutionService;
import com.nexumcraft.platform.delivery.service.DeliveryWorkflowService;
import com.nexumcraft.platform.auth.service.AuthService;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.auth.security.SecurityErrorResponseWriter;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DeliveryController.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@Import(com.nexumcraft.platform.common.web.GlobalExceptionHandler.class)
class DeliveryControllerContractTest {
    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private DeliveryWorkflowService service;

    @MockBean
    private DeliveryExecutionService executionService;

    @MockBean
    private AuthService authService;

    @MockBean
    private PlatformProperties platformProperties;

    @MockBean
    private SecurityErrorResponseWriter securityErrorResponseWriter;

    @Test
    void shouldExposeStableCreateDeliveryContract() throws Exception {
        DeliveryMaterial material = new DeliveryMaterial("test-platform", "workspace-1", "需求", "正文");
        DeliveryRound round = new DeliveryRound("test-platform", "workspace-1", null);
        when(service.createRound(any(), eq("workspace-1"), eq("需求"), eq("正文")))
                .thenReturn(new DeliverySnapshot(material, round, List.of(), List.of()));

        mockMvc.perform(post("/api/v1/workspaces/workspace-1/deliveries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"需求\",\"content\":\"正文\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.material.title").value("需求"))
                .andExpect(jsonPath("$.round.currentStage").value("requirement"));

        verify(service).createRound(any(), eq("workspace-1"), eq("需求"), eq("正文"));
    }

    @Test
    void shouldRejectBlankSourceMaterial() throws Exception {
        mockMvc.perform(post("/api/v1/workspaces/workspace-1/deliveries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\",\"content\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }
}
