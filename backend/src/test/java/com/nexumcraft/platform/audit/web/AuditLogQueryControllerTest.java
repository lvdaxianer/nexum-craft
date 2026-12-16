package com.nexumcraft.platform.audit.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nexumcraft.platform.auth.security.SecurityErrorResponseWriter;
import com.nexumcraft.platform.auth.service.AuthService;
import com.nexumcraft.platform.audit.domain.AuditType;
import com.nexumcraft.platform.audit.service.AuditLogWriter;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.audit.service.AuditLogQueryService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 验证审计查询接口的分页和详情 HTTP 契约。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
@WebMvcTest(AuditLogQueryController.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@Import(com.nexumcraft.platform.common.web.GlobalExceptionHandler.class)
class AuditLogQueryControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuditLogQueryService service;

    @MockBean
    private AuthService authService;

    @MockBean
    private PlatformProperties platformProperties;

    @MockBean
    private SecurityErrorResponseWriter securityErrorResponseWriter;

    @MockBean
    private AuditLogWriter auditLogWriter;

    /**
     * 验证查询参数会进入服务并返回统一分页包络。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @Test
    void shouldExposePagedAuditLogs() throws Exception {
        AuditLogResponse item = new AuditLogResponse(
                UUID.randomUUID(), Instant.parse("2026-12-15T08:00:00Z"), "林墨",
                AuditType.OPERATION, "admin", UUID.randomUUID(), "WORKSPACE_CREATED", "创建工作区",
                "WORKSPACE", "工作区", "workspace-1", "主线开发", "SUCCESS", "10.0.0.8",
                "Browser/1.0", "trace-1", "创建完成");
        when(service.findPage(any(AuditLogQuery.class))).thenReturn(
                PageResponse.of(List.of(item), 1, 20, 1));

        mockMvc.perform(get("/api/v1/audit/logs")
                        .param("keyword", "工作区")
                        .param("result", "SUCCESS")
                        .param("type", "OPERATION")
                        .param("page", "1")
                        .param("pageSize", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].actorName").value("林墨"))
                .andExpect(jsonPath("$.data.items[0].auditType").value("OPERATION"))
                .andExpect(jsonPath("$.data.items[0].actionLabel").value("创建工作区"))
                .andExpect(jsonPath("$.data.items[0].targetTypeLabel").value("工作区"))
                .andExpect(jsonPath("$.data.items[0].clientIp").value("10.0.0.8"));
    }

    /**
     * 验证不存在的详情返回标准 404 状态。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @Test
    void shouldReturnNotFoundForMissingDetail() throws Exception {
        when(service.findById(any(UUID.class))).thenReturn(java.util.Optional.empty());

        mockMvc.perform(get("/api/v1/audit/logs/{id}", UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }

    /** 验证未知日志类型不会泄露框架异常。 */
    @Test
    void shouldRejectUnknownAuditType() throws Exception {
        mockMvc.perform(get("/api/v1/audit/logs").param("type", "UNKNOWN"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }
}
