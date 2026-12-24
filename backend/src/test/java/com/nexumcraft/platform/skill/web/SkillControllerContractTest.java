package com.nexumcraft.platform.skill.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.organization.security.MenuPermissionCatalog;
import com.nexumcraft.platform.project.service.ProjectException;
import com.nexumcraft.platform.skill.domain.SkillDomainException;
import com.nexumcraft.platform.skill.domain.SkillErrorCode;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.domain.SkillResourceDraft;
import com.nexumcraft.platform.skill.domain.SkillResourceVersion;
import com.nexumcraft.platform.skill.service.SkillFileDownload;
import com.nexumcraft.platform.skill.service.SkillResourceService;
import com.nexumcraft.platform.skill.service.SkillAuditService;
import com.nexumcraft.platform.skill.service.SkillGlobalReferenceService;
import com.nexumcraft.platform.skill.service.PersonalSkillLibraryService;
import java.io.ByteArrayOutputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.mockito.ArgumentCaptor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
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
    private static final String PLATFORM_MANAGE_PERMISSION = "platform:user:manage";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private SkillResourceService service;

    @MockBean
    private SkillAuditService auditService;

    @MockBean
    private SkillGlobalReferenceService globalReferenceService;

    @MockBean
    private PersonalSkillLibraryService personalSkillLibraryService;

    private SkillResource resource;

    @BeforeEach
    void stubSkillService() {
        resource = SkillResource.create(PLATFORM_ID, new SkillResourceDraft(
                "Code Review", "review helper", "[\"review\"]", "skill.zip",
                "skills/test/v1/package.zip", "application/zip", 3L, "sha256"));
        when(service.list(anyString(), any(SkillQuery.class)))
                .thenReturn(com.nexumcraft.platform.common.api.PageResponse.of(
                        java.util.List.of(), 1, 20, 0));
        when(service.listOptions(anyString())).thenReturn(List.of());
        when(service.listVersions(anyString(), any(UUID.class), anyInt(), anyInt()))
                .thenReturn(com.nexumcraft.platform.common.api.PageResponse.of(
                        java.util.List.of(), 1, 20, 0));
        when(service.uploadBatch(anyString(), any())).thenReturn(List.of(resource));
        when(service.uploadPersonal(anyString(), any(UUID.class), any())).thenReturn(List.of(resource));
        when(personalSkillLibraryService.list(anyString(), any(UUID.class))).thenReturn(List.of(resource));
        when(service.approve(anyString(), any(UUID.class), anyLong(), anyString())).thenReturn(resource);
        when(service.reject(anyString(), any(UUID.class), anyLong(), anyString())).thenReturn(resource);
        when(service.approveVersion(anyString(), any(UUID.class), anyLong(), anyLong(), anyString()))
                .thenReturn(com.nexumcraft.platform.skill.web.SkillVersionResponse.from(
                        resource, SkillResourceVersion.create(resource, 2L, new SkillResourceDraft(
                                "Code Review", "review helper", "[]", "skill.zip",
                                "skills/test/v2/package.zip", "application/zip", 3L, "sha-v2"))));
        when(service.rejectVersion(anyString(), any(UUID.class), anyLong(), anyLong(), anyString()))
                .thenReturn(com.nexumcraft.platform.skill.web.SkillVersionResponse.from(
                        resource, SkillResourceVersion.create(resource, 2L, new SkillResourceDraft(
                                "Code Review", "review helper", "[]", "skill.zip",
                                "skills/test/v2/package.zip", "application/zip", 3L, "sha-v2"))));
        when(service.setCurrentVersion(anyString(), any(UUID.class), anyLong(), anyLong()))
                .thenReturn(resource);
        when(service.enable(anyString(), any(UUID.class), anyLong())).thenReturn(resource);
        when(service.disable(anyString(), any(UUID.class), anyLong())).thenReturn(resource);
        when(service.publish(anyString(), any(UUID.class), anyLong())).thenReturn(resource);
        when(service.unpublish(anyString(), any(UUID.class), anyLong())).thenReturn(resource);
        when(service.openContent(anyString(), any(UUID.class))).thenReturn(new SkillFileDownload(
                new ByteArrayInputStream(new byte[] {1, 2, 3}), 3L, "application/zip", () -> { }));
        when(service.openVersionContent(anyString(), any(UUID.class), anyLong())).thenReturn(
                new SkillFileDownload(new ByteArrayInputStream(new byte[] {4, 5, 6}),
                        3L, "application/zip", () -> { }));
        doNothing().when(service).delete(anyString(), any(UUID.class), anyLong());
        when(globalReferenceService.reference(anyString(), any(UUID.class), anyLong()))
                .thenReturn(resource);
        when(globalReferenceService.cancel(anyString(), any(UUID.class), anyLong()))
                .thenReturn(resource);
    }

    /**
     * Skill 广场的查询和变更 API 必须要求认证。
     *
     * @throws Exception MockMvc 执行失败
     */
    @Test
    void shouldRequireAuthenticationForSkillApis() throws Exception {
        mockMvc.perform(get("/api/v1/skills"))
                .andExpect(status().isUnauthorized());
        String skillId = TestIds.id(7L).toString();
        mockMvc.perform(post("/api/v1/skills/" + skillId + "/review")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVE\",\"version\":0}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/skills/" + skillId + "/global")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":0}"))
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
                .andExpect(jsonPath("$.data.items").isArray())
                .andExpect(jsonPath("$.data.page").value(1));
    }

    /**
     * 场景模板选项必须使用只返回可用 Skill 的专用契约，不能复用包含停用/下架资源的审核列表。
     *
     * @throws Exception MockMvc 执行失败
     */
    @Test
    void shouldExposeOnlyAvailableSkillOptions() throws Exception {
        mockMvc.perform(get("/api/v1/skills/options")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .authentication(principal("reader", READ_PERMISSION))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());

        verify(service).listOptions(PLATFORM_ID);
    }

    /** 项目用户无需资源广场菜单，也可以读取已发布 Skill 选项。 */
    @Test
    void shouldAllowProjectUserToReadSkillOptions() throws Exception {
        mockMvc.perform(get("/api/v1/skills/options")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .authentication(projectPrincipal("project-user"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
    }

    /**
     * 上传必须是 multipart，并在成功后返回待审核资源摘要。
     *
     * @throws Exception MockMvc 执行失败
     */
    @Test
    void shouldUploadSkillAsPendingReview() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "skill.zip", "application/zip", skillPackage());

        mockMvc.perform(multipart("/api/v1/skills")
                        .file(file)
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .authentication(principal("admin", MANAGE_PERMISSION))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.skills[0].reviewStatus").value("PENDING"))
                .andExpect(jsonPath("$.data.skills[0].enabled").value(false))
                .andExpect(jsonPath("$.data.skills[0].globalReferenced").value(false));

        ArgumentCaptor<com.nexumcraft.platform.skill.service.SkillUpload> upload =
                ArgumentCaptor.forClass(com.nexumcraft.platform.skill.service.SkillUpload.class);
        verify(service).uploadBatch(org.mockito.ArgumentMatchers.eq(PLATFORM_ID), upload.capture());
        org.assertj.core.api.Assertions.assertThat(upload.getValue().originalFilename())
                .isEqualTo("skill.zip");
    }

    /** 个人 Skill 上传直接可用，并通过个人库接口读取。 */
    @Test
    void shouldUploadAndListPersonalSkillsWithoutReview() throws Exception {
        SkillResource personal = SkillResource.createPersonal(
                PLATFORM_ID, TestIds.id(1L), new SkillResourceDraft(
                        "Personal Skill", "personal helper", "[]", "skill.zip",
                        "skills/personal/v1/package.zip", "application/zip", 3L, "sha-personal"));
        when(service.uploadPersonal(anyString(), any(UUID.class), any())).thenReturn(List.of(personal));
        MockMultipartFile file = new MockMultipartFile(
                "file", "skill.zip", "application/zip", skillPackage());

        mockMvc.perform(multipart("/api/v1/skills/mine").file(file)
                        .with(org.springframework.security.test.web.servlet.request
                                .SecurityMockMvcRequestPostProcessors
                                .authentication(principal("reader", READ_PERMISSION))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.skills[0].personal").value(true))
                .andExpect(jsonPath("$.data.skills[0].reviewStatus").value("APPROVED"))
                .andExpect(jsonPath("$.data.skills[0].enabled").value(true));

        mockMvc.perform(get("/api/v1/skills/mine")
                        .with(org.springframework.security.test.web.servlet.request
                                .SecurityMockMvcRequestPostProcessors
                                .authentication(principal("reader", READ_PERMISSION))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].personal").value(false));
    }

    /** 个人上传的多 Skill ZIP 必须返回全部资源并逐项审计。 */
    @Test
    void shouldReturnAndAuditEveryPersonalSkillFromBatchUpload() throws Exception {
        SkillResource personal = SkillResource.createPersonal(
                PLATFORM_ID, TestIds.id(1L), new SkillResourceDraft(
                        "Personal Skill", "personal helper", "[]", "skill.zip",
                        "skills/personal/v1/package.zip", "application/zip", 3L, "sha-personal"));
        SkillResource secondPersonal = SkillResource.createPersonal(
                PLATFORM_ID, TestIds.id(2L), new SkillResourceDraft(
                        "Second Personal Skill", "second helper", "[]", "skills.zip",
                        "skills/personal/v2/package.zip", "application/zip", 4L, "sha-second"));
        when(service.uploadPersonal(anyString(), any(UUID.class), any()))
                .thenReturn(List.of(personal, secondPersonal));

        mockMvc.perform(multipart("/api/v1/skills/mine")
                        .file(new MockMultipartFile(
                                "file", "skills.zip", "application/zip", skillPackage()))
                        .with(org.springframework.security.test.web.servlet.request
                                .SecurityMockMvcRequestPostProcessors
                                .authentication(principal("reader", READ_PERMISSION))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.skills", org.hamcrest.Matchers.hasSize(2)));

        verify(auditService, org.mockito.Mockito.times(2)).record(
                org.mockito.ArgumentMatchers.any(AuthenticatedUser.class),
                org.mockito.ArgumentMatchers.eq("PERSONAL_SKILL_UPLOADED"),
                org.mockito.ArgumentMatchers.nullable(UUID.class),
                org.mockito.ArgumentMatchers.anyString());
    }

    /** 公共 Skill 的加入与移除只操作当前用户个人库绑定。 */
    @Test
    void shouldAddAndRemoveMarketplaceSkillFromPersonalLibrary() throws Exception {
        UUID skillId = TestIds.id(7L);
        var reader = org.springframework.security.test.web.servlet.request
                .SecurityMockMvcRequestPostProcessors.authentication(
                        principal("reader", READ_PERMISSION));

        mockMvc.perform(put("/api/v1/skills/mine/" + skillId).with(reader))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/skills/mine/" + skillId).with(reader))
                .andExpect(status().isNoContent());

        verify(personalSkillLibraryService).add(PLATFORM_ID, TestIds.id(1L), skillId);
        verify(personalSkillLibraryService).remove(PLATFORM_ID, TestIds.id(1L), skillId);
    }

    /** 已审核且已启用资源可以显式引用到 Runtime 全局注册表。 */
    @Test
    void shouldReferenceSkillGlobally() throws Exception {
        UUID skillId = TestIds.id(7L);

        mockMvc.perform(post("/api/v1/skills/" + skillId + "/global")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":0}")
                        .with(org.springframework.security.test.web.servlet.request
                                .SecurityMockMvcRequestPostProcessors
                                .authentication(principal("admin", MANAGE_PERMISSION))))
                .andExpect(status().isOk());

        verify(globalReferenceService).reference(PLATFORM_ID, skillId, 0L);
    }

    /** 取消全局引用使用 DELETE，并携带乐观锁版本。 */
    @Test
    void shouldCancelGlobalSkillReference() throws Exception {
        UUID skillId = TestIds.id(7L);

        mockMvc.perform(delete("/api/v1/skills/" + skillId + "/global")
                        .param("version", "0")
                        .with(org.springframework.security.test.web.servlet.request
                                .SecurityMockMvcRequestPostProcessors
                                .authentication(principal("admin", MANAGE_PERMISSION))))
                .andExpect(status().isOk());

        verify(globalReferenceService).cancel(PLATFORM_ID, skillId, 0L);
    }

    /** 全局引用门禁失败必须返回稳定的冲突错误码。 */
    @Test
    void shouldExposeGlobalReferenceConflict() throws Exception {
        UUID skillId = TestIds.id(7L);
        when(globalReferenceService.reference(PLATFORM_ID, skillId, 0L))
                .thenThrow(new SkillDomainException(SkillErrorCode.GLOBAL_REFERENCE_NOT_ALLOWED));

        mockMvc.perform(post("/api/v1/skills/" + skillId + "/global")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":0}")
                        .with(org.springframework.security.test.web.servlet.request
                                .SecurityMockMvcRequestPostProcessors
                                .authentication(principal("admin", MANAGE_PERMISSION))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("SKILL_GLOBAL_REFERENCE_NOT_ALLOWED"));
    }

    /** Skill 元数据校验失败时必须把可操作提示返回给前端。 */
    @Test
    void shouldExposeActionableSkillUploadValidationMessage() throws Exception {
        String message = "Skill \"backend-reliability-guidelines\" 的 description 超过 500 字符，请缩短后重试";
        when(service.uploadPersonal(anyString(), any(UUID.class), any()))
                .thenThrow(new SkillDomainException(SkillErrorCode.INVALID_RESOURCE, message));

        mockMvc.perform(multipart("/api/v1/skills/mine")
                        .file(new MockMultipartFile(
                                "file", "skills.zip", "application/zip", skillPackage()))
                        .with(org.springframework.security.test.web.servlet.request
                                .SecurityMockMvcRequestPostProcessors
                                .authentication(principal("reader", READ_PERMISSION))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("SKILL_INVALID_RESOURCE"))
                .andExpect(jsonPath("$.message").value(message));
    }

    /** Runtime 全局操作失败必须返回服务不可用且不能泄漏内部细节。 */
    @Test
    void shouldExposeGlobalRuntimeUnavailable() throws Exception {
        UUID skillId = TestIds.id(7L);
        when(globalReferenceService.reference(PLATFORM_ID, skillId, 0L))
                .thenThrow(new ProjectException(ApiErrorCode.SKILL_GLOBAL_RUNTIME_UNAVAILABLE));

        mockMvc.perform(post("/api/v1/skills/" + skillId + "/global")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":0}")
                        .with(org.springframework.security.test.web.servlet.request
                                .SecurityMockMvcRequestPostProcessors
                                .authentication(principal("admin", MANAGE_PERMISSION))))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.errorCode").value("SKILL_GLOBAL_RUNTIME_UNAVAILABLE"));
    }

    /**
     * 审核、启停、发布/下架和删除必须有明确的版本门禁。
     *
     * @throws Exception MockMvc 执行失败
     */
    @Test
    void shouldExposeSkillLifecycleActions() throws Exception {
        String actor = "{\"decision\":\"APPROVE\",\"version\":0}";
        String skillId = TestIds.id(7L).toString();
        mockMvc.perform(post("/api/v1/skills/" + skillId + "/review")
                        .contentType(MediaType.APPLICATION_JSON).content(actor)
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .authentication(principal("admin", MANAGE_PERMISSION))))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/skills/" + skillId + "/enabled")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":true,\"version\":1}")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .authentication(principal("admin", MANAGE_PERMISSION))))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/skills/" + skillId + "/publication")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"published\":true,\"version\":2}")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .authentication(principal("admin", MANAGE_PERMISSION))))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/skills/" + skillId + "/content")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .authentication(principal("reader", READ_PERMISSION))))
                .andExpect(status().isOk())
                        .andExpect(content().contentType(MediaType.parseMediaType("application/zip")));
        mockMvc.perform(delete("/api/v1/skills/" + skillId).param("version", "3")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .authentication(principal("admin", MANAGE_PERMISSION))))
                .andExpect(status().isNoContent());
    }

    /**
     * 版本历史、精确下载、版本审核和当前版本切换必须有独立 REST 契约。
     *
     * @throws Exception MockMvc 执行失败
     */
    @Test
    void shouldExposeVersionRoutes() throws Exception {
        var admin = org.springframework.security.test.web.servlet.request
                .SecurityMockMvcRequestPostProcessors.authentication(
                        principal("admin", MANAGE_PERMISSION));
        var reader = org.springframework.security.test.web.servlet.request
                .SecurityMockMvcRequestPostProcessors.authentication(
                        principal("reader", READ_PERMISSION));

        String skillId = TestIds.id(7L).toString();
        mockMvc.perform(get("/api/v1/skills/" + skillId + "/versions").with(reader))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isArray());
        mockMvc.perform(get("/api/v1/skills/" + skillId + "/versions/2/content").with(reader))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.parseMediaType("application/zip")));
        mockMvc.perform(post("/api/v1/skills/" + skillId + "/versions/2/review")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVE\",\"version\":0}")
                        .with(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(2));
        mockMvc.perform(post("/api/v1/skills/" + skillId + "/versions/2/current")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"version\":0}")
                        .with(admin))
                .andExpect(status().isOk());
    }

    /**
     * 普通读取权限不能执行上传、审核和删除。
     *
     * @throws Exception MockMvc 执行失败
     */
    @Test
    void shouldRejectMutationWithoutSkillManagePermission() throws Exception {
        mockMvc.perform(post("/api/v1/skills/" + TestIds.id(7L) + "/review")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVE\",\"version\":0}")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .authentication(principal("reader", READ_PERMISSION))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
    }

    /** 项目用户可以使用已发布选项，但不能调用资源管理写接口。 */
    @Test
    void shouldRejectProjectUserFromSkillMutation() throws Exception {
        mockMvc.perform(post("/api/v1/skills/" + TestIds.id(7L) + "/review")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVE\",\"version\":0}")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .authentication(projectPrincipal("project-user"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
    }

    /**
     * 平台管理员已有的平台管理权限可以管理 Skill。
     *
     * @throws Exception MockMvc 执行失败
     */
    @Test
    void shouldAllowPlatformAdministratorToManageSkills() throws Exception {
        mockMvc.perform(post("/api/v1/skills/" + TestIds.id(7L) + "/review")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVE\",\"version\":0}")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                .authentication(principal("platform-admin", PLATFORM_MANAGE_PERMISSION))))
                .andExpect(status().isOk());
    }

    private static UsernamePasswordAuthenticationToken principal(
            String username, String permission) {
        Set<String> permissionCodes = new HashSet<>(Set.of(permission));
        permissionCodes.add(MenuPermissionCatalog.SKILLS);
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

    private static byte[] skillPackage() throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            zip.putNextEntry(new ZipEntry("SKILL.md"));
            zip.write("# Skill".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return output.toByteArray();
    }
}
