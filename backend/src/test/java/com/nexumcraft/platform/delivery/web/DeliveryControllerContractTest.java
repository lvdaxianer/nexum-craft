package com.nexumcraft.platform.delivery.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nexumcraft.platform.delivery.domain.DeliveryMaterial;
import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.delivery.domain.DeliveryRound;
import com.nexumcraft.platform.delivery.domain.DeliveryStage;
import com.nexumcraft.platform.delivery.service.DeliveryExecutionService;
import com.nexumcraft.platform.delivery.service.DeliveryException;
import com.nexumcraft.platform.delivery.service.DeliveryWorkflowService;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.auth.service.AuthService;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.auth.security.SecurityErrorResponseWriter;
import com.nexumcraft.platform.audit.service.AuditLogWriter;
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

    @MockBean
    private AuditLogWriter auditLogWriter;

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
                .andExpect(jsonPath("$.data.material.title").value("需求"))
                .andExpect(jsonPath("$.data.round.currentStage").value("requirement"));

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

    @Test
    void shouldExposeSnapshotAndAllDeliveryActions() throws Exception {
        DeliveryMaterial material = new DeliveryMaterial("test-platform", "workspace-1", "需求", "正文");
        DeliveryRound round = new DeliveryRound("test-platform", "workspace-1", null);
        DeliverySnapshot snapshot = new DeliverySnapshot(material, round, List.of(), List.of());
        when(service.snapshot(any(), eq(TestIds.id(8L)))).thenReturn(snapshot);
        when(service.generate(any(), eq(TestIds.id(8L)), eq(DeliveryStage.PRD), eq("# PRD"))).thenReturn(snapshot);
        when(service.review(any(), eq(TestIds.id(8L)), eq(DeliveryStage.PRD), eq(1L), eq(true), eq("通过")))
                .thenReturn(snapshot);
        when(service.bindNexumSession(any(), eq(TestIds.id(8L)), eq("session-1"))).thenReturn(snapshot);
        when(executionService.runTests(any(), eq(TestIds.id(8L)))).thenReturn(snapshot);
        when(executionService.deploy(any(), eq(TestIds.id(8L)))).thenReturn(snapshot);

        mockMvc.perform(get("/api/v1/deliveries/" + TestIds.id(8L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.round.workspaceId").value("workspace-1"));
        mockMvc.perform(post("/api/v1/deliveries/" + TestIds.id(8L) + "/artifacts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stage\":\"prd\",\"content\":\"# PRD\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/deliveries/" + TestIds.id(8L) + "/artifacts/prd/review")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":1,\"approved\":true,\"comment\":\"通过\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/deliveries/" + TestIds.id(8L) + "/nexum-session")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionId\":\"session-1\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/deliveries/" + TestIds.id(8L) + "/testing/run"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/deliveries/" + TestIds.id(8L) + "/deployment/run"))
                .andExpect(status().isOk());

        verify(service).snapshot(any(), eq(TestIds.id(8L)));
        verify(executionService).runTests(any(), eq(TestIds.id(8L)));
        verify(executionService).deploy(any(), eq(TestIds.id(8L)));
    }

    @Test
    void shouldReturnStableConflictForIllegalTransition() throws Exception {
        doThrow(new DeliveryException(ApiErrorCode.DELIVERY_INVALID_STATE))
                .when(executionService).deploy(any(), eq(TestIds.id(8L)));

        mockMvc.perform(post("/api/v1/deliveries/" + TestIds.id(8L) + "/deployment/run"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("DELIVERY_INVALID_STATE"));
    }

    @Test
    void shouldForwardIdempotencyKeyForCreate() throws Exception {
        DeliveryMaterial material = new DeliveryMaterial("test-platform", "workspace-1", "需求", "正文");
        DeliveryRound round = new DeliveryRound("test-platform", "workspace-1", null);
        when(service.createRound(any(), eq("workspace-1"), eq("需求"), eq("正文"), eq("create-1")))
                .thenReturn(new DeliverySnapshot(material, round, List.of(), List.of()));

        mockMvc.perform(post("/api/v1/workspaces/workspace-1/deliveries")
                        .header("Idempotency-Key", "create-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"需求\",\"content\":\"正文\"}"))
                .andExpect(status().isCreated());

        verify(service).createRound(any(), eq("workspace-1"), eq("需求"), eq("正文"), eq("create-1"));
    }
}
