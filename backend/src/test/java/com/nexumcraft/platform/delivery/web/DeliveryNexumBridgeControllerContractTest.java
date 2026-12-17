package com.nexumcraft.platform.delivery.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nexumcraft.platform.common.web.GlobalExceptionHandler;
import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.auth.service.AuthService;
import com.nexumcraft.platform.auth.security.SecurityErrorResponseWriter;
import com.nexumcraft.platform.audit.service.AuditLogWriter;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.delivery.service.DeliveryNexumBridgeService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DeliveryNexumBridgeController.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@Import(GlobalExceptionHandler.class)
class DeliveryNexumBridgeControllerContractTest {
    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private DeliveryNexumBridgeService bridgeService;

    @MockBean
    private AuthService authService;

    @MockBean
    private PlatformProperties platformProperties;

    @MockBean
    private SecurityErrorResponseWriter securityErrorResponseWriter;

    @MockBean
    private AuditLogWriter auditLogWriter;

    @Test
    void routesRoundScopedChatProtocolPathToBridgeService() throws Exception {
        mockMvc.perform(get(
                        "/api/v1/deliveries/" + TestIds.id(42L) + "/nexum/api/nexum/session/session-1/state"))
                .andExpect(status().isOk());

        verify(bridgeService).proxy(
                isNull(), eq(TestIds.id(42L)), eq("/api/nexum/session/session-1/state"),
                any(HttpServletRequest.class), any(HttpServletResponse.class));
    }
}
