package com.nexumcraft.platform.prompt.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.organization.security.MenuPermissionCatalog;
import com.nexumcraft.platform.prompt.service.PromptAuditService;
import com.nexumcraft.platform.prompt.service.PromptDomainException;
import com.nexumcraft.platform.prompt.service.PromptResourceService;
import com.nexumcraft.platform.skill.domain.SkillPublicationStatus;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import java.util.List;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 固化 Prompt 创建、审核发布和新建项目选项 REST 契约。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-10
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PromptControllerTest {
    private static final String PLATFORM_ID = "test-platform";
    private static final String MANAGE_PERMISSION = "platform:skill:manage";
    private static final String READ_PERMISSION = "platform:skill:read";
    private static final UUID PROMPT_ID = TestIds.id(71L);

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PromptResourceService service;

    @MockBean
    private PromptAuditService auditService;

    private PromptResponse pending;
    private PromptResponse published;
    private PromptVersionSummaryResponse versionSummary;
    private PromptVersionDetailResponse versionDetail;

    @BeforeEach
    void stubService() {
        pending = response(SkillReviewStatus.PENDING, SkillPublicationStatus.OFFLINE, false);
        published = response(SkillReviewStatus.APPROVED, SkillPublicationStatus.PUBLIC, true);
        versionSummary = new PromptVersionSummaryResponse(TestIds.id(81L), PROMPT_ID, 1,
                java.time.Instant.parse("2026-12-10T10:00:00Z"), true);
        versionDetail = new PromptVersionDetailResponse(TestIds.id(81L), PROMPT_ID, 1,
                "你是一名资深架构师...", java.time.Instant.parse("2026-12-10T10:00:00Z"), true);
        when(service.create(anyString(), any(PromptRequest.class))).thenReturn(pending);
        when(service.setPublication(eq(PLATFORM_ID), eq(PROMPT_ID), eq(true), eq(0L)))
                .thenThrow(new PromptDomainException(ApiErrorCode.PROMPT_REVIEW_REQUIRED));
        when(service.review(eq(PLATFORM_ID), eq(PROMPT_ID), any(PromptReviewRequest.class), anyString()))
                .thenReturn(published);
        when(service.setPublication(eq(PLATFORM_ID), eq(PROMPT_ID), eq(true), eq(1L)))
                .thenReturn(published);
        when(service.listOptions(PLATFORM_ID)).thenReturn(List.of(published));
        when(service.listVersions(eq(PLATFORM_ID), eq(PROMPT_ID), eq(1), eq(20)))
                .thenReturn(new com.nexumcraft.platform.common.api.PageResponse<>(
                        List.of(versionSummary), 1, 20, 1, 1));
        when(service.getVersion(PLATFORM_ID, PROMPT_ID, 1)).thenReturn(versionDetail);
    }

    @Test
    void shouldCreatePromptAsPendingAndOffline() throws Exception {
        mockMvc.perform(post("/api/v1/prompts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"架构设计","description":"架构方案产出",
                                 "tags":["design"],"content":"你是一名资深架构师..."}
                                """)
                        .with(authentication(principal("user", MANAGE_PERMISSION))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.reviewStatus").value("PENDING"))
                .andExpect(jsonPath("$.data.publicationStatus").value("OFFLINE"))
                .andExpect(jsonPath("$.data.enabled").value(false));
    }

    @Test
    void shouldRejectPublicationBeforeReview() throws Exception {
        mockMvc.perform(post("/api/v1/prompts/{id}/publication", PROMPT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"published\":true,\"lockVersion\":0}")
                        .with(authentication(principal("admin", MANAGE_PERMISSION))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("PROMPT_REVIEW_REQUIRED"));
    }

    @Test
    void shouldReviewThenPublishPrompt() throws Exception {
        mockMvc.perform(post("/api/v1/prompts/{id}/review", PROMPT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVE\",\"lockVersion\":0}")
                        .with(authentication(principal("admin", MANAGE_PERMISSION))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reviewStatus").value("APPROVED"));

        mockMvc.perform(post("/api/v1/prompts/{id}/publication", PROMPT_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"published\":true,\"lockVersion\":1}")
                        .with(authentication(principal("admin", MANAGE_PERMISSION))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.publicationStatus").value("PUBLIC"))
                .andExpect(jsonPath("$.data.enabled").value(true));
    }

    @Test
    void shouldListOnlyPublishedPromptOptionsWithContent() throws Exception {
        mockMvc.perform(get("/api/v1/prompts/options")
                        .with(authentication(principal("reader", READ_PERMISSION))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].content").value("你是一名资深架构师..."))
                .andExpect(jsonPath("$.data[0].reviewStatus").value("APPROVED"));
    }

    /** 项目用户无需 Prompt 广场菜单，也可以读取已发布 Prompt 选项。 */
    @Test
    void shouldAllowProjectUserToReadPromptOptions() throws Exception {
        mockMvc.perform(get("/api/v1/prompts/options")
                        .with(authentication(projectPrincipal("project-user"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].publicationStatus").value("PUBLIC"));
    }

    @Test
    void shouldDeletePromptWithExpectedLockVersion() throws Exception {
        mockMvc.perform(delete("/api/v1/prompts/{id}", PROMPT_ID)
                        .param("lockVersion", "0")
                        .with(authentication(principal("admin", MANAGE_PERMISSION))))
                .andExpect(status().isNoContent());

        verify(service).delete(PLATFORM_ID, PROMPT_ID, 0L);
    }

    @Test
    void shouldListPromptVersionHistoryWithPagination() throws Exception {
        mockMvc.perform(get("/api/v1/prompts/{id}/versions", PROMPT_ID)
                        .param("page", "1")
                        .param("pageSize", "20")
                        .with(authentication(principal("admin", READ_PERMISSION))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].version").value(1))
                .andExpect(jsonPath("$.data.items[0].current").value(true))
                .andExpect(jsonPath("$.data.total").value(1));

        verify(service).listVersions(PLATFORM_ID, PROMPT_ID, 1, 20);
    }

    @Test
    void shouldReadPromptVersionDetail() throws Exception {
        mockMvc.perform(get("/api/v1/prompts/{id}/versions/{version}", PROMPT_ID, 1)
                        .with(authentication(principal("admin", READ_PERMISSION))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(1))
                .andExpect(jsonPath("$.data.content").value("你是一名资深架构师..."))
                .andExpect(jsonPath("$.data.current").value(true));

        verify(service).getVersion(PLATFORM_ID, PROMPT_ID, 1);
    }

    @Test
    void shouldRejectVersionHistoryWhenPageSizeExceedsApiLimit() throws Exception {
        mockMvc.perform(get("/api/v1/prompts/{id}/versions", PROMPT_ID)
                        .param("page", "1")
                        .param("pageSize", "101")
                        .with(authentication(principal("admin", READ_PERMISSION))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    private static PromptResponse response(SkillReviewStatus reviewStatus,
                                           SkillPublicationStatus publicationStatus,
                                           boolean enabled) {
        return new PromptResponse(PROMPT_ID, "架构设计", "架构方案产出", List.of("design"),
                "你是一名资深架构师...", 1, reviewStatus, publicationStatus, enabled, 0L);
    }

    private static UsernamePasswordAuthenticationToken principal(String username, String permission) {
        Set<String> permissionCodes = new HashSet<>(Set.of(permission));
        permissionCodes.add(MenuPermissionCatalog.PROMPTS);
        return authenticatedPrincipal(username, permissionCodes);
    }

    private static UsernamePasswordAuthenticationToken projectPrincipal(String username) {
        return authenticatedPrincipal(username, Set.of(MenuPermissionCatalog.PROJECTS));
    }

    private static UsernamePasswordAuthenticationToken authenticatedPrincipal(
            String username, Set<String> permissionCodes) {
        AuthenticatedUser actor = new AuthenticatedUser(
                TestIds.id(1L), PLATFORM_ID, username, Set.of(), permissionCodes);
        return new UsernamePasswordAuthenticationToken(actor, null, actor.getAuthorities());
    }
}
