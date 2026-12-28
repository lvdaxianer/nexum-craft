package com.nexumcraft.platform.scenario.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.organization.security.MenuPermissionCatalog;
import com.nexumcraft.platform.scenario.service.ScenarioTemplateDomainException;
import com.nexumcraft.platform.scenario.service.ScenarioTemplateService;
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
 * 固化场景模板资源门禁、审核发布与可用性选项 REST 契约。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-10
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ScenarioTemplateControllerTest {
    private static final String PLATFORM_ID = "test-platform";
    private static final String MANAGE_PERMISSION = "platform:skill:manage";
    private static final String READ_PERMISSION = "platform:skill:read";
    private static final UUID TEMPLATE_ID = TestIds.id(81L);
    private static final UUID PROMPT_ID = TestIds.id(71L);
    private static final UUID SKILL_ID = TestIds.id(41L);

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ScenarioTemplateService service;

    private ScenarioTemplateResponse available;

    @BeforeEach
    void stubService() {
        available = response(true, null);
        when(service.create(anyString(), any(ScenarioTemplateRequest.class))).thenReturn(available);
        when(service.review(eq(PLATFORM_ID), eq(TEMPLATE_ID), any(ScenarioTemplateReviewRequest.class),
                anyString())).thenReturn(response(true, null));
        when(service.setPublication(eq(PLATFORM_ID), eq(TEMPLATE_ID), any(ScenarioTemplatePublicationRequest.class),
                eq("admin")))
                .thenReturn(response(true, null));
        when(service.listOptions(PLATFORM_ID)).thenReturn(List.of(
                available, response(false, "SKILL_DISABLED")));
    }

    @Test
    void shouldRejectTemplateWhenPromptOrSkillIsNotPublic() throws Exception {
        when(service.create(anyString(), any(ScenarioTemplateRequest.class)))
                .thenThrow(new ScenarioTemplateDomainException(ApiErrorCode.TEMPLATE_INVALID_RESOURCE));

        mockMvc.perform(post("/api/v1/scenario-templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"前端研发","icon":"🧩","description":"研发场景",
                                 "promptId":"00000000-0000-0000-0000-000000000071",
                                 "skillIds":["00000000-0000-0000-0000-000000000041"]}
                                """)
                        .with(authentication(principal("user", MANAGE_PERMISSION))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("TEMPLATE_INVALID_RESOURCE"));
    }

    @Test
    void shouldCreateTemplateWithPromptAndSkillSnapshots() throws Exception {
        mockMvc.perform(post("/api/v1/scenario-templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"前端研发","icon":"🧩","description":"研发场景",
                                 "promptId":"00000000-0000-0000-0000-000000000071",
                                 "skillIds":["00000000-0000-0000-0000-000000000041"]}
                                """)
                        .with(authentication(principal("user", MANAGE_PERMISSION))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.promptVersion").value(2))
                .andExpect(jsonPath("$.data.skills[0].version").value(3))
                .andExpect(jsonPath("$.data.available").value(true));
    }

    @Test
    void shouldAllowTemplateWithoutSkills() throws Exception {
        mockMvc.perform(post("/api/v1/scenario-templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"纯 Prompt 场景","icon":"📝","description":"仅使用提示词",
                                 "promptId":"00000000-0000-0000-0000-000000000071","skillIds":[]}
                                """)
                        .with(authentication(principal("user", MANAGE_PERMISSION))))
                .andExpect(status().isCreated());
    }

    @Test
    void shouldReviewAndPublishTemplate() throws Exception {
        mockMvc.perform(post("/api/v1/scenario-templates/{id}/review", TEMPLATE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVE\",\"lockVersion\":0}")
                        .with(authentication(principal("admin", MANAGE_PERMISSION))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reviewStatus").value("APPROVED"));

        mockMvc.perform(post("/api/v1/scenario-templates/{id}/publication", TEMPLATE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"published\":true,\"lockVersion\":1}")
                        .with(authentication(principal("admin", MANAGE_PERMISSION))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.publicationStatus").value("PUBLIC"));
    }

    @Test
    void shouldExposeUnavailableReasonWhenSourceSkillIsDisabled() throws Exception {
        mockMvc.perform(get("/api/v1/scenario-templates/options")
                        .with(authentication(principal("reader", READ_PERMISSION))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].available").value(true))
                .andExpect(jsonPath("$.data[1].available").value(false))
                .andExpect(jsonPath("$.data[1].unavailableReason").value("SKILL_DISABLED"));
    }

    /** 项目用户无需模板广场菜单，也可以读取已发布模板选项。 */
    @Test
    void shouldAllowProjectUserToReadTemplateOptions() throws Exception {
        mockMvc.perform(get("/api/v1/scenario-templates/options")
                        .with(authentication(projectPrincipal("project-user"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].available").value(true));
    }

    @Test
    void shouldReturnPaginatedTemplateManagementList() throws Exception {
        when(service.list(PLATFORM_ID, 2, 10)).thenReturn(
                PageResponse.of(List.of(card(true, null)), 2, 10, 11));

        mockMvc.perform(get("/api/v1/scenario-templates")
                        .param("page", "2")
                        .param("pageSize", "10")
                        .with(authentication(principal("admin", READ_PERMISSION))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].id").value(TEMPLATE_ID.toString()))
                .andExpect(jsonPath("$.data.page").value(2))
                .andExpect(jsonPath("$.data.pageSize").value(10))
                .andExpect(jsonPath("$.data.total").value(11));
    }

    @Test
    void shouldExposeVersionHistoryAndReadOnlyDetail() throws Exception {
        ScenarioTemplateVersionSummaryResponse summary = new ScenarioTemplateVersionSummaryResponse(
                2, "前端研发", 3, 1, "hash-v2", "admin", null, true);
        ScenarioTemplateVersionDetailResponse detail = new ScenarioTemplateVersionDetailResponse(
                2, "前端研发", "🧩", "研发场景", PROMPT_ID, TestIds.id(72L),
                "固定 Prompt 正文", List.of(new ScenarioTemplateVersionSkillResponse(
                        SKILL_ID, 3L, "代码规范", "skills/code.zip", 0)),
                "hash-v2", "admin", null, true);
        when(service.listVersions(PLATFORM_ID, TEMPLATE_ID, 1, 20))
                .thenReturn(PageResponse.of(List.of(summary), 1, 20, 1));
        when(service.getVersion(PLATFORM_ID, TEMPLATE_ID, 2)).thenReturn(detail);

        mockMvc.perform(get("/api/v1/scenario-templates/{id}/versions", TEMPLATE_ID)
                        .with(authentication(principal("admin", READ_PERMISSION))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].version").value(2))
                .andExpect(jsonPath("$.data.items[0].current").value(true));
        mockMvc.perform(get("/api/v1/scenario-templates/{id}/versions/{version}", TEMPLATE_ID, 2)
                        .with(authentication(principal("admin", READ_PERMISSION))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.promptContent").value("固定 Prompt 正文"))
                .andExpect(jsonPath("$.data.skills[0].objectKey").value("skills/code.zip"));
    }

    @Test
    void shouldUpdateDraftWithLockVersion() throws Exception {
        when(service.update(eq(PLATFORM_ID), eq(TEMPLATE_ID), any(ScenarioTemplateUpdateRequest.class)))
                .thenReturn(response(true, null));

        mockMvc.perform(put("/api/v1/scenario-templates/{id}", TEMPLATE_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"前端研发二版","icon":"🧩","description":"研发场景二版",
                                 "promptId":"00000000-0000-0000-0000-000000000071",
                                 "skillIds":[],"lockVersion":1}
                                """)
                        .with(authentication(principal("admin", MANAGE_PERMISSION))))
                .andExpect(status().isOk());
    }

    @Test
    void shouldDeleteTemplateWithLockVersion() throws Exception {
        mockMvc.perform(delete("/api/v1/scenario-templates/{id}", TEMPLATE_ID)
                        .param("lockVersion", "2")
                        .with(authentication(principal("admin", MANAGE_PERMISSION))))
                .andExpect(status().isNoContent());

        verify(service).delete(PLATFORM_ID, TEMPLATE_ID, 2L);
    }

    private static ScenarioTemplateResponse response(boolean available, String reason) {
        return new ScenarioTemplateResponse(
                TEMPLATE_ID, "前端研发", "🧩", "研发场景", PROMPT_ID, 2,
                "你是一名资深前端工程师", List.of(new ScenarioTemplateSkillResponse(
                        SKILL_ID, "代码规范", 3)), SkillReviewStatus.APPROVED,
                SkillPublicationStatus.PUBLIC, true, 1L, available, reason, 1);
    }

    private static ScenarioTemplateCardResponse card(boolean available, String reason) {
        return new ScenarioTemplateCardResponse(
                TEMPLATE_ID, "前端研发", "🧩", "研发场景", PROMPT_ID, 2, 1,
                SkillReviewStatus.APPROVED, SkillPublicationStatus.PUBLIC, true, 1L, available, reason, 1);
    }

    private static UsernamePasswordAuthenticationToken principal(String username, String permission) {
        Set<String> permissionCodes = new HashSet<>(Set.of(permission));
        permissionCodes.add(MenuPermissionCatalog.SCENARIO_TEMPLATES);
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
