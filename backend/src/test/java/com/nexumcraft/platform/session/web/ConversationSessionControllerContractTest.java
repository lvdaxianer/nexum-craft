package com.nexumcraft.platform.session.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.auth.service.AuthService;
import com.nexumcraft.platform.auth.security.SecurityErrorResponseWriter;
import com.nexumcraft.platform.audit.service.AuditLogWriter;
import com.nexumcraft.platform.common.web.GlobalExceptionHandler;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.session.domain.ConversationSessionStatus;
import com.nexumcraft.platform.session.service.ConversationSessionService;
import com.nexumcraft.platform.session.service.PersonalSkillSessionSyncService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/** 验证快速会话 Controller 的 HTTP 路由、幂等头和分页契约。 */
@WebMvcTest(ConversationSessionController.class)
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@Import(GlobalExceptionHandler.class)
class ConversationSessionControllerContractTest {
    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ConversationSessionService service;

    @MockBean
    private PersonalSkillSessionSyncService personalSkillSyncService;

    @MockBean
    private AuthService authService;

    @MockBean
    private PlatformProperties platformProperties;

    @MockBean
    private SecurityErrorResponseWriter securityErrorResponseWriter;

    @MockBean
    private AuditLogWriter auditLogWriter;

    @Test
    void createsSessionWithRequiredIdempotencyHeader() throws Exception {
        ConversationSessionResponse response = new ConversationSessionResponse(
                TestIds.id(31L), "新会话", "DEFAULT", "ACTIVE", TestIds.id(32L), null,
                null, null, null, List.of());
        when(service.create(any(), any(), eq("create-1"))).thenReturn(response);

        mockMvc.perform(post("/api/v1/sessions")
                        .header("Idempotency-Key", "create-1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"blank\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(TestIds.id(31L).toString()))
                .andExpect(jsonPath("$.data.title").value("新会话"));

        verify(service).create(any(), any(), eq("create-1"));
    }

    @Test
    void forwardsStatusAndPaginationQueryParameters() throws Exception {
        when(service.list(any(), eq("bug"), eq(null), eq(ConversationSessionStatus.ARCHIVED),
                eq(1), eq(10), eq("createdAt"), eq("desc")))
                .thenReturn(new ConversationSessionPageResponse(List.of(), 1, 10, 0, 0, false));

        mockMvc.perform(get("/api/v1/sessions")
                        .queryParam("q", "bug")
                        .queryParam("status", "ARCHIVED")
                        .queryParam("page", "1")
                        .queryParam("size", "10")
                        .queryParam("sort", "createdAt")
                        .queryParam("direction", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.size").value(10));

        verify(service).list(any(), eq("bug"), eq(null), eq(ConversationSessionStatus.ARCHIVED),
                eq(1), eq(10), eq("createdAt"), eq("desc"));
    }

    @Test
    void sessionListReturnsCardsWithoutRuntimeMessageBody() throws Exception {
        ConversationSessionCardResponse card = new ConversationSessionCardResponse(
                TestIds.id(35L), "卡片会话", "MANUAL", "ACTIVE", TestIds.id(36L), null,
                null, null, List.of(), 1L);
        when(service.list(any(), eq(null), eq(null), eq(null), eq(0), eq(20),
                eq("updatedAt"), eq("desc")))
                .thenReturn(new ConversationSessionPageResponse(List.of(card), 0, 20, 1, 1, false));

        mockMvc.perform(get("/api/v1/sessions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].id").value(TestIds.id(35L).toString()))
                .andExpect(jsonPath("$.data.items[0].messageSummary").doesNotExist());
    }

    @Test
    void forksSessionWithRequiredIdempotencyHeader() throws Exception {
        ConversationSessionResponse response = new ConversationSessionResponse(
                TestIds.id(41L), "新会话", "DEFAULT", "ACTIVE", TestIds.id(42L), TestIds.id(43L),
                null, null, "", List.of());
        when(service.fork(any(), eq(TestIds.id(43L)), eq("fork-1"))).thenReturn(response);

        mockMvc.perform(post("/api/v1/sessions/{id}/fork", TestIds.id(43L))
                        .header("Idempotency-Key", "fork-1"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.forkedFromId").value(TestIds.id(43L).toString()));

        verify(service).fork(any(), eq(TestIds.id(43L)), eq("fork-1"));
    }

    @Test
    void permanentlyDeletesAnArchivedSession() throws Exception {
        mockMvc.perform(delete("/api/v1/sessions/{id}", TestIds.id(44L)))
                .andExpect(status().isNoContent());

        verify(service).delete(any(), eq(TestIds.id(44L)));
    }

    @Test
    void batchArchivesSelectedSessionsAndReturnsPerItemResult() throws Exception {
        UUID sessionId = TestIds.id(46L);
        when(service.batchArchive(any(), any())).thenReturn(
                new BatchSessionActionResponse("ARCHIVE", 1, List.of(sessionId), List.of()));

        mockMvc.perform(post("/api/v1/sessions/batch/archive")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionIds\":[\"" + sessionId + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.action").value("ARCHIVE"))
                .andExpect(jsonPath("$.data.successIds[0]").value(sessionId.toString()))
                .andExpect(jsonPath("$.data.failed").isEmpty());

        verify(service).batchArchive(any(), any());
    }

    @Test
    void batchDeletesSelectedArchivedSessionsAndReturnsFailures() throws Exception {
        UUID sessionId = TestIds.id(47L);
        when(service.batchDelete(any(), any())).thenReturn(
                new BatchSessionActionResponse(
                        "DELETE", 1, List.of(),
                        List.of(new BatchSessionActionFailure(sessionId, "DELIVERY_NEXUM_UNAVAILABLE", "Runtime 清理失败"))));

        mockMvc.perform(post("/api/v1/sessions/batch/delete")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionIds\":[\"" + sessionId + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.action").value("DELETE"))
                .andExpect(jsonPath("$.data.successIds").isEmpty())
                .andExpect(jsonPath("$.data.failed[0].id").value(sessionId.toString()))
                .andExpect(jsonPath("$.data.failed[0].errorCode").value("DELIVERY_NEXUM_UNAVAILABLE"));

        verify(service).batchDelete(any(), any());
    }

    @Test
    void rejectsAnEmptyBatchBeforeCallingTheService() throws Exception {
        mockMvc.perform(post("/api/v1/sessions/batch/archive")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessionIds\":[]}"))
                .andExpect(status().isBadRequest());

        verify(service, org.mockito.Mockito.never()).batchArchive(any(), any());
    }

    @Test
    void synchronizesPersonalSkillsForSession() throws Exception {
        when(personalSkillSyncService.sync(any(), eq(TestIds.id(45L))))
                .thenReturn(new PersonalSkillSyncResponse(
                        TestIds.id(45L), "fingerprint-v1", true));

        mockMvc.perform(post("/api/v1/sessions/{id}/personal-skills/sync", TestIds.id(45L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sessionId").value(TestIds.id(45L).toString()))
                .andExpect(jsonPath("$.data.fingerprint").value("fingerprint-v1"))
                .andExpect(jsonPath("$.data.changed").value(true));

        verify(personalSkillSyncService).sync(any(), eq(TestIds.id(45L)));
    }
}
