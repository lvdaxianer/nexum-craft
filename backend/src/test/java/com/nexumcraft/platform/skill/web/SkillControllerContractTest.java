package com.nexumcraft.platform.skill.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.mock.web.MockMultipartFile;

/**
 * 固化 Skill 广场 REST 路由、双 Tab 查询和生命周期契约。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SkillControllerContractTest {
    private static final String PLATFORM_ID = "test-platform";
    private static final String MANAGE_PERMISSION = "platform:skill:manage";
    private static final String READ_PERMISSION = "platform:skill:read";

    @Autowired
    private MockMvc mockMvc;

    /**
     * Skill 广场的查询和变更 API 必须要求认证。
     *
     * @throws Exception MockMvc 执行失败
     */
    @Test
    void shouldRequireAuthenticationForSkillApis() throws Exception {
        mockMvc.perform(get("/api/v1/skills"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/skills/7/review")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVE\",\"version\":0}"))
                .andExpect(status().isUnauthorized());
    }

    /**
     * 已审核与待审核必须通过同一分页接口的 reviewStatus 参数区分。
     *
     * @throws Exception MockMvc 执行失败
     */
    @Test
    void shouldListSkillsByReviewTab() throws Exception {
        mockMvc.perform(get("/api/v1/skills")
                        .param("reviewStatus", "PENDING")
                        .param("page", "1")
                        .param("pageSize", "20")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .authentication(principal("reader", READ_PERMISSION))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.page").value(1));
    }

    /**
     * 上传必须是 multipart，并在成功后返回待审核资源摘要。
     *
     * @throws Exception MockMvc 执行失败
     */
    @Test
    void shouldUploadSkillAsPendingReview() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "skill.zip", "application/zip", "zip-bytes".getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(multipart("/api/v1/skills")
                        .file(file)
                        .param("name", "Code Review")
                        .param("description", "review helper")
                        .param("tags", "[\"review\"]")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .authentication(principal("admin", MANAGE_PERMISSION))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reviewStatus").value("PENDING"))
                .andExpect(jsonPath("$.enabled").value(false));
    }

    /**
     * 审核、启停、发布/下架和删除必须有明确的版本门禁。
     *
     * @throws Exception MockMvc 执行失败
     */
    @Test
    void shouldExposeSkillLifecycleActions() throws Exception {
        String actor = "{\"decision\":\"APPROVE\",\"version\":0}";
        mockMvc.perform(post("/api/v1/skills/7/review")
                        .contentType(MediaType.APPLICATION_JSON).content(actor)
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .authentication(principal("admin", MANAGE_PERMISSION))))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/skills/7/enabled")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":true,\"version\":1}")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .authentication(principal("admin", MANAGE_PERMISSION))))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/skills/7/publication")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"published\":true,\"version\":2}")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .authentication(principal("admin", MANAGE_PERMISSION))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/skills/7/content")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .authentication(principal("reader", READ_PERMISSION))))
                .andExpect(status().isOk())
                        .andExpect(content().contentType(MediaType.parseMediaType("application/zip")));
        mockMvc.perform(delete("/api/v1/skills/7").param("version", "3")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .authentication(principal("admin", MANAGE_PERMISSION))))
                .andExpect(status().isNoContent());
    }

    /**
     * 普通读取权限不能执行上传、审核和删除。
     *
     * @throws Exception MockMvc 执行失败
     */
    @Test
    void shouldRejectMutationWithoutSkillManagePermission() throws Exception {
        mockMvc.perform(post("/api/v1/skills/7/review")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVE\",\"version\":0}")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .authentication(principal("reader", READ_PERMISSION))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
    }

    private static UsernamePasswordAuthenticationToken principal(
            String username, String permission) {
        AuthenticatedUser actor = new AuthenticatedUser(
                1L, PLATFORM_ID, username, Set.of(), Set.of(permission));
        return new UsernamePasswordAuthenticationToken(actor, null, actor.getAuthorities());
    }
}
