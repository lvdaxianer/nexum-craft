package com.nexumcraft.platform.session.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.audit.service.AuditLogWriter;
import com.nexumcraft.platform.auth.security.SecurityErrorResponseWriter;
import com.nexumcraft.platform.auth.service.AuthService;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.common.web.GlobalExceptionHandler;
import com.nexumcraft.platform.session.monitor.SessionMonitorKind;
import com.nexumcraft.platform.session.monitor.SessionMonitorStatus;
import com.nexumcraft.platform.session.monitor.SessionMonitorService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 验证会话监控 Controller 的 URL、分页边界、字段序列化与统一响应包裹。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
@WebMvcTest(SessionMonitorController.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@Import(GlobalExceptionHandler.class)
class SessionMonitorControllerContractTest {
    private static final String URL = "/api/v1/session-monitors";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private SessionMonitorService service;

    @MockBean
    private AuthService authService;

    @MockBean
    private PlatformProperties platformProperties;

    @MockBean
    private SecurityErrorResponseWriter securityErrorResponseWriter;

    @MockBean
    private AuditLogWriter auditLogWriter;

    /**
     * 默认参数返回统一 envelope 与完整监控字段。
     *
     * @throws Exception MockMvc 调用异常
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void returnsUnifiedEnvelopeWithDefaultPageAndSize() throws Exception {
        var actor = new com.nexumcraft.platform.auth.security.AuthenticatedUser(
                TestIds.id(1L), "platform-a", "alice", java.util.Set.of(), java.util.Set.of());
        SessionMonitorItemResponse item = sampleItem();
        when(service.list(any(), eq(0), eq(10))).thenReturn(
                new SessionMonitorPageResponse(List.of(item), 0, 10, false));

        mockMvc.perform(get(URL).principal(new TestingAuthenticationToken(actor, "pw")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.pageSize").value(10))
                .andExpect(jsonPath("$.data.hasNext").value(false))
                .andExpect(jsonPath("$.data.items[0].key").value(item.key()))
                .andExpect(jsonPath("$.data.items[0].kind").value("WORKSPACE"))
                .andExpect(jsonPath("$.data.items[0].status").value("RUNNING"))
                .andExpect(jsonPath("$.data.items[0].progressText").value("正在执行 git status"))
                .andExpect(jsonPath("$.data.items[0].stale").value(false));

        verify(service).list(any(), eq(0), eq(10));
    }

    /**
     * 显式分页参数被原样转发给服务层。
     *
     * @throws Exception MockMvc 调用异常
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void forwardsExplicitPageAndSizeParameters() throws Exception {
        when(service.list(any(), eq(1), eq(5))).thenReturn(
                new SessionMonitorPageResponse(List.of(), 1, 5, false));
        mockMvc.perform(get(URL).queryParam("page", "1").queryParam("size", "5"))
                .andExpect(status().isOk());
        verify(service).list(any(), eq(1), eq(5));
    }

    /**
     * size 大于 10、小于 1 或 page 为负数时返回 400 且不调用服务层。
     *
     * @throws Exception MockMvc 调用异常
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void rejectsOutOfBoundsPaginationWithBadRequest() throws Exception {
        mockMvc.perform(get(URL).queryParam("size", "11")).andExpect(status().isBadRequest());
        mockMvc.perform(get(URL).queryParam("size", "0")).andExpect(status().isBadRequest());
        mockMvc.perform(get(URL).queryParam("page", "-1")).andExpect(status().isBadRequest());
        verify(service, never()).list(any(), anyInt(), anyInt());
    }

    /**
     * 构造一条包含核心字段的监控响应记录。
     *
     * @return 示例监控项
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    private SessionMonitorItemResponse sampleItem() {
        return new SessionMonitorItemResponse(
                "workspace:" + TestIds.id(2L), SessionMonitorKind.WORKSPACE, TestIds.id(3L), TestIds.id(2L),
                null, "测试工作区", SessionMonitorStatus.RUNNING, "正在执行 git status",
                0, Instant.parse("2026-12-26T10:00:00Z"), Instant.parse("2026-12-26T10:01:00Z"), 42L, false);
    }

/**
     * 逗号分隔 recentKeys 被绑定为列表并透传四参数服务重载，recentItems 正常序列化。
     *
     * @throws Exception MockMvc 调用异常
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void bindsCommaSeparatedRecentKeysAndSerializesRecentItems() throws Exception {
        SessionMonitorItemResponse recent = sampleItem();
        String wsKey = recent.key();
        String qKey = "quick:" + TestIds.id(77L);
        when(service.list(any(), eq(0), eq(10), eq(List.of(wsKey, qKey)))).thenReturn(
                new com.nexumcraft.platform.session.web.SessionMonitorPageResponse(
                        List.of(), 0, 10, false, List.of(recent)));

        mockMvc.perform(get(URL).queryParam("recentKeys", wsKey + "," + qKey))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recentItems").isArray())
                .andExpect(jsonPath("$.data.recentItems.length()").value(1))
                .andExpect(jsonPath("$.data.recentItems[0].key").value(wsKey));

        verify(service).list(any(), eq(0), eq(10), eq(List.of(wsKey, qKey)));
    }

    /**
     * 未传 recentKeys 时响应仍包含空 recentItems 数组，旧四参数构造器兼容。
     *
     * @throws Exception MockMvc 调用异常
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void returnsEmptyRecentItemsArrayByDefault() throws Exception {
        when(service.list(any(), eq(0), eq(10))).thenReturn(
                new com.nexumcraft.platform.session.web.SessionMonitorPageResponse(List.of(), 0, 10, false));

        mockMvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recentItems").isArray())
                .andExpect(jsonPath("$.data.recentItems.length()").value(0));
    }

    /**
     * 传入 11 个 recentKeys 值时返回 400 且不调用服务层。
     *
     * @throws Exception MockMvc 调用异常
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void rejectsElevenRecentKeysWithBadRequest() throws Exception {
        String[] eleven = java.util.stream.IntStream.range(0, 11)
                .mapToObj(i -> "quick:00000000-0000-0000-0000-00000000000" + (i % 10))
                .toArray(String[]::new);

        mockMvc.perform(get(URL).queryParam("recentKeys", eleven))
                .andExpect(status().isBadRequest());

        verify(service, never()).list(any(), anyInt(), anyInt());
        verify(service, never()).list(any(), anyInt(), anyInt(), any());
    }
}
