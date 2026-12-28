package com.nexumcraft.platform.project.web;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.auth.PasswordEncryptionTestSupport;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.prompt.domain.PromptResource;
import com.nexumcraft.platform.prompt.domain.PromptVersion;
import com.nexumcraft.platform.prompt.repository.PromptResourceRepository;
import com.nexumcraft.platform.prompt.repository.PromptVersionRepository;
import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.auth.repository.UserSessionRepository;
import com.nexumcraft.platform.auth.service.CaptchaCodeGenerator;
import com.nexumcraft.platform.auth.service.PasswordEncryptionService;
import com.nexumcraft.platform.model.domain.ModelCapability;
import com.nexumcraft.platform.model.domain.ModelConfiguration;
import com.nexumcraft.platform.model.domain.ModelConfigurationDraft;
import com.nexumcraft.platform.model.domain.ModelServiceSource;
import com.nexumcraft.platform.model.domain.ModelType;
import com.nexumcraft.platform.model.repository.ModelConfigurationRepository;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.project.repository.ProjectRepositoryConfigurationRepository;
import com.nexumcraft.platform.project.repository.ProjectProvisioningRepository;
import com.nexumcraft.platform.project.repository.ProjectTemplateSnapshotRepository;
import com.nexumcraft.platform.project.repository.ProjectTemplateSnapshotSkillRepository;
import com.nexumcraft.platform.project.domain.ProjectTemplateSnapshot;
import com.nexumcraft.platform.project.domain.ProjectTemplateSnapshotSkill;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.domain.ProjectProvisioning;
import com.nexumcraft.platform.project.domain.ProjectProvisioningStatus;
import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.project.service.ProjectException;
import com.nexumcraft.platform.project.service.GitCloneExecutor;
import com.nexumcraft.platform.project.service.GitCloneResult;
import com.nexumcraft.platform.scenario.domain.ScenarioTemplate;
import com.nexumcraft.platform.scenario.domain.ScenarioTemplateDraft;
import com.nexumcraft.platform.scenario.domain.ScenarioTemplateSkill;
import com.nexumcraft.platform.scenario.repository.ScenarioTemplateRepository;
import com.nexumcraft.platform.scenario.repository.ScenarioTemplateSkillRepository;
import com.nexumcraft.platform.scenario.service.ScenarioTemplateVersionService;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.domain.SkillResourceDraft;
import com.nexumcraft.platform.skill.domain.SkillResourceVersion;
import com.nexumcraft.platform.skill.repository.SkillResourceRepository;
import com.nexumcraft.platform.skill.repository.SkillResourceVersionRepository;
import com.nexumcraft.platform.settings.repository.PlatformSettingRepository;
import com.nexumcraft.platform.session.service.NexumSessionGateway;
import com.nexumcraft.platform.session.service.NexumSessionResult;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceSnapshotRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceTaskRepository;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.organization.domain.Permission;
import com.nexumcraft.platform.organization.domain.Role;
import com.nexumcraft.platform.organization.domain.RolePermission;
import com.nexumcraft.platform.organization.domain.UserRole;
import com.nexumcraft.platform.organization.repository.PermissionRepository;
import com.nexumcraft.platform.organization.repository.RolePermissionRepository;
import com.nexumcraft.platform.organization.repository.RoleRepository;
import com.nexumcraft.platform.organization.repository.UserRoleRepository;
import com.nexumcraft.platform.organization.security.MenuPermissionCatalog;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 验证项目双模型绑定 REST 契约。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProjectControllerTest {
    private static final String PLATFORM_ID = "test-platform";
    private static final String PASSWORD = "correct-password";
    private UUID adminUserId;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PasswordEncryptionService passwordEncryptionService;

    @Autowired
    private PlatformUserRepository userRepository;

    @Autowired
    private UserSessionRepository sessionRepository;

    @Autowired
    private ModelConfigurationRepository modelRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectRepositoryConfigurationRepository projectRepositoryConfigurationRepository;

    @Autowired
    private ProjectProvisioningRepository projectProvisioningRepository;

    @Autowired
    private ProjectTemplateSnapshotRepository projectTemplateSnapshotRepository;

    @Autowired
    private ProjectTemplateSnapshotSkillRepository projectTemplateSnapshotSkillRepository;

    @Autowired
    private PromptResourceRepository promptResourceRepository;

    @Autowired
    private PromptVersionRepository promptVersionRepository;

    @Autowired
    private SkillResourceRepository skillResourceRepository;

    @Autowired
    private SkillResourceVersionRepository skillResourceVersionRepository;

    @Autowired
    private ScenarioTemplateRepository scenarioTemplateRepository;

    @Autowired
    private ScenarioTemplateSkillRepository scenarioTemplateSkillRepository;

    @Autowired
    private ScenarioTemplateVersionService scenarioTemplateVersionService;

    @Autowired
    private PlatformSettingRepository platformSettingRepository;

    @Autowired
    private WorkspaceRepository workspaceRepository;

    @Autowired
    private WorkspaceTaskRepository workspaceTaskRepository;

    @Autowired
    private WorkspaceSnapshotRepository workspaceSnapshotRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private UserRoleRepository userRoleRepository;

    @Autowired
    private RolePermissionRepository rolePermissionRepository;

    @MockBean
    private CaptchaCodeGenerator captchaCodeGenerator;

    @MockBean
    private NexumSessionGateway nexumSessionGateway;

    @MockBean
    private GitCloneExecutor gitCloneExecutor;

    @BeforeEach
    void prepareUsersAndModels() {
        org.mockito.Mockito.when(captchaCodeGenerator.generate()).thenReturn("ABCD");
        org.mockito.Mockito.when(gitCloneExecutor.clone(
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.nullable(com.nexumcraft.platform.identity.service.GitCredentialMaterial.class)))
                .thenReturn(GitCloneResult.succeeded());
        sessionRepository.deleteAll();
        workspaceSnapshotRepository.deleteAll();
        workspaceTaskRepository.deleteAll();
        workspaceRepository.deleteAll();
        projectTemplateSnapshotSkillRepository.deleteAll();
        projectTemplateSnapshotRepository.deleteAll();
        projectProvisioningRepository.deleteAll();
        projectRepositoryConfigurationRepository.deleteAll();
        projectRepository.deleteAll();
        platformSettingRepository.deleteAll();
        modelRepository.deleteAll();
        rolePermissionRepository.deleteAll();
        userRoleRepository.deleteAll();
        userRepository.deleteAll();
        permissionRepository.deleteAll();
        roleRepository.deleteAll();
        PlatformUser admin = saveUser("admin", "平台管理员");
        adminUserId = admin.getId();
        Role role = roleRepository.saveAndFlush(new Role(
                PLATFORM_ID, "platform-admin", "平台管理员", "项目测试角色", false));
        PlatformUser developer = saveUser("developer", "开发者");
        Role developerRole = roleRepository.saveAndFlush(new Role(
                PLATFORM_ID, "project-admin", "项目管理员", "项目隔离测试角色", false));
        Permission permission = permissionRepository.saveAndFlush(new Permission(
                PLATFORM_ID, "platform:user:manage", "平台管理", "项目测试权限"));
        Permission menuPermission = permissionRepository.saveAndFlush(new Permission(
                PLATFORM_ID, MenuPermissionCatalog.PROJECTS, "项目", "项目菜单"));
        Permission settingsMenuPermission = permissionRepository.saveAndFlush(new Permission(
                PLATFORM_ID, MenuPermissionCatalog.SETTINGS, "平台设置", "平台设置菜单"));
        Permission modelsMenuPermission = permissionRepository.saveAndFlush(new Permission(
                PLATFORM_ID, MenuPermissionCatalog.MODELS, "模型广场", "模型菜单"));
        userRoleRepository.saveAndFlush(new UserRole(PLATFORM_ID, admin.getId(), role.getId()));
        userRoleRepository.saveAndFlush(new UserRole(PLATFORM_ID, developer.getId(), developerRole.getId()));
        rolePermissionRepository.saveAndFlush(
                new RolePermission(PLATFORM_ID, role.getId(), permission.getId()));
        rolePermissionRepository.saveAndFlush(
                new RolePermission(PLATFORM_ID, role.getId(), menuPermission.getId()));
        rolePermissionRepository.saveAndFlush(
                new RolePermission(PLATFORM_ID, role.getId(), settingsMenuPermission.getId()));
        rolePermissionRepository.saveAndFlush(
                new RolePermission(PLATFORM_ID, role.getId(), modelsMenuPermission.getId()));
        rolePermissionRepository.saveAndFlush(
                new RolePermission(PLATFORM_ID, developerRole.getId(), menuPermission.getId()));
    }

    @Test
    void shouldIsolateProjectsForOrdinaryUsersButKeepPlatformAdminVisibility() throws Exception {
        String adminToken = login("admin");
        ModelConfiguration textModel = saveModel("scope-text-" + System.nanoTime(),
                ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel("scope-vision-" + System.nanoTime(),
                ModelType.MULTIMODAL, true, PLATFORM_ID);
        String body = projectBody(textModel.getId(), multimodalModel.getId());
        UUID projectId = UUID.fromString(objectMapper.readTree(mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString()).path("data").path("id").asText());

        String developerToken = login("developer");
        mockMvc.perform(get("/api/v1/projects")
                        .header("Authorization", bearer(developerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isEmpty())
                .andExpect(jsonPath("$.data.total").value(0));
        mockMvc.perform(get("/api/v1/projects/{id}", projectId)
                        .header("Authorization", bearer(developerToken)))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/projects")
                        .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].id").value(projectId.toString()));
    }

    /**
     * 验证项目列表按默认页大小返回筛选后的分页元数据。
     *
     * @throws Exception MockMvc 请求失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-27
     */
    @Test
    void shouldReturnPagedProjectsWithDefaultSizeAndFilters() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("paged-text", ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel("paged-vision", ModelType.MULTIMODAL, true, PLATFORM_ID);
        List<ProjectConfiguration> projects = IntStream.range(0, 11)
                .mapToObj(index -> new ProjectConfiguration(
                        PLATFORM_ID, adminUserId, "压测默认项目-" + index, "分页测试",
                        ProjectType.BLANK, "空白目录", textModel.getId(), multimodalModel.getId()))
                .toList();
        projectRepository.saveAllAndFlush(projects);
        ProjectConfiguration archived = new ProjectConfiguration(
                PLATFORM_ID, adminUserId, "压测默认项目-归档", "分页测试",
                ProjectType.BLANK, "空白目录", textModel.getId(), multimodalModel.getId());
        archived.archive();
        projectRepository.saveAndFlush(archived);
        projectRepository.saveAndFlush(new ProjectConfiguration(
                PLATFORM_ID, adminUserId, "其它项目", "不应匹配",
                ProjectType.BLANK, "空白目录", textModel.getId(), multimodalModel.getId()));

        mockMvc.perform(get("/api/v1/projects")
                        .param("like", "压测默认")
                        .param("archived", "false")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isArray())
                .andExpect(jsonPath("$.data.items.length()").value(10))
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.pageSize").value(10))
                .andExpect(jsonPath("$.data.total").value(11))
                .andExpect(jsonPath("$.data.totalPages").value(2));
    }

    @Test
    void shouldRejectProjectPageSizeAboveServerLimit() throws Exception {
        String token = login("admin");

        mockMvc.perform(get("/api/v1/projects")
                        .param("size", "101")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturnIndependentProjectSummaryCounts() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("summary-text", ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel("summary-vision", ModelType.MULTIMODAL, true, PLATFORM_ID);
        projectRepository.saveAndFlush(new ProjectConfiguration(
                PLATFORM_ID, adminUserId, "汇总进行中", "汇总测试", ProjectType.BLANK,
                "空白目录", textModel.getId(), multimodalModel.getId()));
        ProjectConfiguration archived = new ProjectConfiguration(
                PLATFORM_ID, adminUserId, "汇总已归档", "汇总测试", ProjectType.BLANK,
                "空白目录", textModel.getId(), multimodalModel.getId());
        archived.archive();
        projectRepository.saveAndFlush(archived);

        mockMvc.perform(get("/api/v1/projects/summary")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.activeCount").value(1))
                .andExpect(jsonPath("$.data.archivedCount").value(1));
    }

    @Test
    void shouldReturnProjectOptionsWithoutProjectDetails() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("options-text", ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel("options-vision", ModelType.MULTIMODAL, true, PLATFORM_ID);
        projectRepository.saveAndFlush(new ProjectConfiguration(
                PLATFORM_ID, adminUserId, "选项项目", "不应返回详情", ProjectType.BLANK,
                "空白目录", textModel.getId(), multimodalModel.getId()));

        mockMvc.perform(get("/api/v1/projects/options")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].name").value("选项项目"))
                .andExpect(jsonPath("$.data[0].archived").value(false))
                .andExpect(jsonPath("$.data[0].description").doesNotExist())
                .andExpect(jsonPath("$.data[0].textModel").doesNotExist());
    }

    @Test
    void shouldCreateProjectWithTwoModelsAndReloadBindings() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("text-" + System.nanoTime(), ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel(
                "vision-" + System.nanoTime(), ModelType.MULTIMODAL, true, PLATFORM_ID);
        String body = objectMapper.writeValueAsString(Map.of(
                "name", "订单服务重构",
                "description", "项目双模型绑定测试",
                "type", "git",
                "source", "https://git.example.com/orders.git",
                "textModelId", textModel.getId(),
                "multimodalModelId", multimodalModel.getId()));

        String response = mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.textModel.id").value(textModel.getId().toString()))
                .andExpect(jsonPath("$.data.textModel.type").value("text-generation"))
                .andExpect(jsonPath("$.data.multimodalModel.id").value(multimodalModel.getId().toString()))
                .andExpect(jsonPath("$.data.multimodalModel.type").value("multimodal"))
                .andReturn().getResponse().getContentAsString();
        String projectId = objectMapper.readTree(response).path("data").path("id").asText();

        mockMvc.perform(get("/api/v1/projects")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].id").value(projectId))
                .andExpect(jsonPath("$.data.items[0].textModel").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].multimodalModel").doesNotExist());
        mockMvc.perform(get("/api/v1/projects/{id}", projectId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.multimodalModel.id").value(multimodalModel.getId().toString()));
    }

    @Test
    void shouldPersistMultipleGitRepositoriesInStableOrderAndExposeDerivedDirectories() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("multi-text-" + System.nanoTime(), ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel("multi-vision-" + System.nanoTime(), ModelType.MULTIMODAL, true, PLATFORM_ID);
        String body = objectMapper.writeValueAsString(Map.of(
                "name", "前后端多仓库项目",
                "description", "前端和后端分开维护",
                "type", "git",
                "textModelId", textModel.getId(),
                "multimodalModelId", multimodalModel.getId(),
                "repositories", List.of(
                        Map.of("source", "https://git.example.com/team/frontend.git", "purpose", "前端", "branch", "main"),
                        Map.of("source", "https://git.example.com/team/backend.git", "purpose", "后端", "branch", "release/stable"))));

        String response = mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.source").value("https://git.example.com/team/frontend.git"))
                .andExpect(jsonPath("$.data.repositories[0].source").value("https://git.example.com/team/frontend.git"))
                .andExpect(jsonPath("$.data.repositories[0].purpose").value("前端"))
                .andExpect(jsonPath("$.data.repositories[0].branch").value("main"))
                .andExpect(jsonPath("$.data.repositories[0].directoryName").value("frontend"))
                .andExpect(jsonPath("$.data.repositories[1].source").value("https://git.example.com/team/backend.git"))
                .andExpect(jsonPath("$.data.repositories[1].directoryName").value("backend"))
                .andReturn().getResponse().getContentAsString();
        UUID projectId = UUID.fromString(objectMapper.readTree(response).path("data").path("id").asText());

        org.junit.jupiter.api.Assertions.assertEquals(
                List.of("frontend", "backend"),
                projectRepositoryConfigurationRepository.findByPlatformIdAndProjectIdOrderBySortOrderAscIdAsc(
                                PLATFORM_ID, projectId).stream()
                        .map(configuration -> configuration.getDirectoryName()).toList());
    }

    @Test
    void shouldRejectDuplicateRepositorySourceOrDerivedDirectoryBeforeCreatingProject() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("duplicate-text-" + System.nanoTime(), ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel("duplicate-vision-" + System.nanoTime(), ModelType.MULTIMODAL, true, PLATFORM_ID);
        String body = objectMapper.writeValueAsString(Map.of(
                "name", "重复仓库项目",
                "description", "不应部分创建",
                "type", "git",
                "textModelId", textModel.getId(),
                "multimodalModelId", multimodalModel.getId(),
                "repositories", List.of(
                        Map.of("source", "https://git.example.com/team/A.git", "branch", "main"),
                        Map.of("source", "ssh://git.example.com/team/A.git", "branch", "main"))));

        mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("PROJECT_REPOSITORY_CONFLICT"));
        org.junit.jupiter.api.Assertions.assertEquals(0, projectRepository.count());
        org.junit.jupiter.api.Assertions.assertEquals(0, projectRepositoryConfigurationRepository.count());
    }

    @Test
    void shouldRejectUnsafeRepositoryDirectoryWithoutCreatingProject() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("unsafe-text-" + System.nanoTime(), ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel("unsafe-vision-" + System.nanoTime(), ModelType.MULTIMODAL, true, PLATFORM_ID);
        String body = objectMapper.writeValueAsString(Map.of(
                "name", "不安全仓库项目",
                "description", "不应执行 Clone",
                "type", "git",
                "textModelId", textModel.getId(),
                "multimodalModelId", multimodalModel.getId(),
                "repositories", List.of(Map.of("source", "https://git.example.com/team/.git", "branch", "main"))));

        mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("PROJECT_REPOSITORY_INVALID"));
        org.junit.jupiter.api.Assertions.assertEquals(0, projectRepository.count());
    }

    @Test
    void shouldExposeLegacySingleSourceProjectAsOneRepository() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("legacy-text-" + System.nanoTime(), ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel("legacy-vision-" + System.nanoTime(), ModelType.MULTIMODAL, true, PLATFORM_ID);
        ProjectConfiguration project = projectRepository.saveAndFlush(new ProjectConfiguration(
                PLATFORM_ID, adminUserId, "旧单仓库项目", "兼容读取", ProjectType.GIT,
                "https://git.example.com/team/legacy.git", textModel.getId(), multimodalModel.getId()));
        workspaceRepository.saveAndFlush(new WorkspaceConfiguration(
                PLATFORM_ID, project.getId(), "旧工作区", ProjectType.GIT, "release/stable",
                "/tmp/legacy-project", List.of()));

        mockMvc.perform(get("/api/v1/projects/{id}", project.getId())
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.repositories[0].source").value("https://git.example.com/team/legacy.git"))
                .andExpect(jsonPath("$.data.repositories[0].branch").value("release/stable"))
                .andExpect(jsonPath("$.data.repositories[0].directoryName").value("legacy"));
    }

    @Test
    void shouldPersistTheSelectedScenarioSeparatelyFromTheCodeSource() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("text-" + System.nanoTime(), ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel(
                "vision-" + System.nanoTime(), ModelType.MULTIMODAL, true, PLATFORM_ID);

        String body = objectMapper.writeValueAsString(Map.of(
                "name", "长期问答项目",
                "description", "场景模板测试",
                "scenario", "qa",
                "type", "blank",
                "source", "空白目录",
                "textModelId", textModel.getId(),
                "multimodalModelId", multimodalModel.getId()));

        mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.scenario").value("qa"));
    }

    @Test
    void shouldCreateCustomProjectWhenPromptIsMissing() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("text-custom-optional-" + System.nanoTime(),
                ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel("vision-custom-optional-" + System.nanoTime(),
                ModelType.MULTIMODAL, true, PLATFORM_ID);
        String body = objectMapper.writeValueAsString(Map.of(
                "name", "无场景 Prompt 的 Git 项目",
                "description", "CUSTOM Prompt 可选",
                "scenario", "custom",
                "type", "git",
                "source", "https://git.example.com/team/app.git",
                "textModelId", textModel.getId(),
                "multimodalModelId", multimodalModel.getId()));

        mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.scenario").value("custom"))
                .andExpect(jsonPath("$.data.type").value("git"));
    }

    @Test
    void shouldClonePromptAndSkillSnapshotsWhenCreatingCustomProject() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("text-custom-snapshot-" + System.nanoTime(),
                ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel("vision-custom-snapshot-" + System.nanoTime(),
                ModelType.MULTIMODAL, true, PLATFORM_ID);
        PromptResource prompt = PromptResource.create(PLATFORM_ID, "架构设计", "架构方案", "[]");
        prompt = promptResourceRepository.saveAndFlush(prompt);
        PromptVersion promptVersion = promptVersionRepository.saveAndFlush(PromptVersion.create(
                PLATFORM_ID, prompt.getId(), 1, "你是一名资深架构师，请输出可执行方案。"));
        prompt.approve("admin");
        prompt.enable();
        prompt.publish();
        promptResourceRepository.saveAndFlush(prompt);
        SkillResourceDraft draft = new SkillResourceDraft(
                "代码规范", "代码审查规则", "[]", "skill.zip", "skills/code-style-v3.zip",
                "application/zip", 12L, "sha256-code-style-v3");
        SkillResource skill = SkillResource.create(PLATFORM_ID, draft);
        skill = skillResourceRepository.saveAndFlush(skill);
        SkillResourceVersion skillVersion = SkillResourceVersion.create(skill, 1L, draft);
        skillVersion.approve("admin");
        skillResourceVersionRepository.saveAndFlush(skillVersion);
        skill.approve("admin");
        skill.enable();
        skill.publish();
        skillResourceRepository.saveAndFlush(skill);
        ScenarioTemplate template = scenarioTemplateRepository.saveAndFlush(ScenarioTemplate.create(
                PLATFORM_ID, "架构设计", "🏛️", "架构方案模板", prompt.getId(), promptVersion.getId(),
                promptVersion.getContent()));
        template.approve("admin");
        template.enable();
        template.publish();
        scenarioTemplateRepository.saveAndFlush(template);
        scenarioTemplateSkillRepository.saveAndFlush(ScenarioTemplateSkill.create(
                template.getId(), skill.getId(), skill.getVersion(), skill.getName(), skill.getObjectKey(), 0));
        scenarioTemplateVersionService.publish(template, "admin");

        String body = objectMapper.writeValueAsString(Map.ofEntries(
                Map.entry("name", "快照固化项目"),
                Map.entry("description", "创建时复制 Prompt 与 Skill"),
                Map.entry("scenario", "custom"),
                Map.entry("type", "blank"),
                Map.entry("source", "空白目录"),
                Map.entry("templateId", template.getId()),
                Map.entry("templateVersion", 1),
                Map.entry("textModelId", textModel.getId()),
                Map.entry("multimodalModelId", multimodalModel.getId())));

        String response = mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.scenario").value("custom"))
                .andReturn().getResponse().getContentAsString();
        UUID projectId = UUID.fromString(objectMapper.readTree(response).path("data").path("id").asText());
        ProjectTemplateSnapshot snapshot = projectTemplateSnapshotRepository.findByProjectId(projectId)
                .orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals(template.getId(), snapshot.getSourceTemplateId());
        org.junit.jupiter.api.Assertions.assertEquals(promptVersion.getContent(), snapshot.getPromptContent());
        ProjectTemplateSnapshotSkill snapshotSkill = projectTemplateSnapshotSkillRepository
                .findBySnapshotIdOrderBySortOrderAscIdAsc(snapshot.getId()).get(0);
        org.junit.jupiter.api.Assertions.assertEquals(skill.getId(), snapshotSkill.getSkillId());
        org.junit.jupiter.api.Assertions.assertEquals(skill.getVersion(), snapshotSkill.getSkillVersion());
        org.junit.jupiter.api.Assertions.assertEquals(skill.getObjectKey(), snapshotSkill.getObjectKey());
        ProjectConfiguration project = projectRepository.findById(projectId).orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals(promptVersion.getContent(), project.getPromptSnapshot());

        prompt = promptResourceRepository.findById(prompt.getId()).orElseThrow();
        prompt.updateDraft("架构设计 v2", "更新后的描述", "[]");
        promptResourceRepository.saveAndFlush(prompt);
        ProjectTemplateSnapshot unchanged = projectTemplateSnapshotRepository.findByProjectId(projectId)
                .orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals("你是一名资深架构师，请输出可执行方案。",
                unchanged.getPromptContent());
    }

    @Test
    void shouldBindRequestedPublishedTemplateVersionAndSurviveTemplateDeletion() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("text-version-binding-" + System.nanoTime(),
                ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel("vision-version-binding-" + System.nanoTime(),
                ModelType.MULTIMODAL, true, PLATFORM_ID);
        PromptResource prompt = promptResourceRepository.saveAndFlush(
                PromptResource.create(PLATFORM_ID, "版本绑定 Prompt", "版本正文", "[]"));
        PromptVersion promptVersion = promptVersionRepository.saveAndFlush(
                PromptVersion.create(PLATFORM_ID, prompt.getId(), 1, "模板版本一正文"));
        prompt.approve("admin");
        prompt.enable();
        prompt.publish();
        promptResourceRepository.saveAndFlush(prompt);
        ScenarioTemplate template = scenarioTemplateRepository.saveAndFlush(ScenarioTemplate.create(
                PLATFORM_ID, "版本绑定模板", "✦", "版本绑定", prompt.getId(), promptVersion.getId(),
                promptVersion.getContent()));
        template.approve("admin");
        template.enable();
        template.publish();
        scenarioTemplateRepository.saveAndFlush(template);
        scenarioTemplateVersionService.publish(template, "admin");
        template = scenarioTemplateRepository.findById(template.getId()).orElseThrow();
        template.updateDraft(new ScenarioTemplateDraft(
                "版本绑定模板 v2", "✦", "后续版本", prompt.getId(), promptVersion.getId(),
                promptVersion.getContent()));
        template.approve("admin");
        template.enable();
        template.publish();
        scenarioTemplateRepository.saveAndFlush(template);
        scenarioTemplateVersionService.publish(template, "admin");

        String body = objectMapper.writeValueAsString(Map.of(
                "name", "固定版本项目",
                "description", "只绑定发布时选择的模板版本",
                "scenario", "custom",
                "type", "blank",
                "source", "空白目录",
                "templateId", template.getId(),
                "templateVersion", 1,
                "textModelId", textModel.getId(),
                "multimodalModelId", multimodalModel.getId()));

        String response = mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.templateId").value(template.getId().toString()))
                .andExpect(jsonPath("$.data.templateVersion").value(1))
                .andReturn().getResponse().getContentAsString();
        UUID projectId = UUID.fromString(objectMapper.readTree(response).path("data").path("id").asText());
        ProjectTemplateSnapshot snapshot = projectTemplateSnapshotRepository.findByProjectId(projectId).orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals(1, snapshot.getSourceTemplateVersion());
        org.junit.jupiter.api.Assertions.assertEquals("模板版本一正文", snapshot.getPromptContent());

        template = scenarioTemplateRepository.findById(template.getId()).orElseThrow();
        template.disable();
        template.delete();
        scenarioTemplateRepository.saveAndFlush(template);

        mockMvc.perform(get("/api/v1/projects/{id}", projectId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.templateId").value(template.getId().toString()))
                .andExpect(jsonPath("$.data.templateVersion").value(1));
    }

    @Test
    void shouldProvisionTheFirstWorkspaceReferencesAndSessionForQa() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("text-" + System.nanoTime(), ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel(
                "vision-" + System.nanoTime(), ModelType.MULTIMODAL, true, PLATFORM_ID);
        org.mockito.Mockito.when(nexumSessionGateway.getOrCreate(org.mockito.ArgumentMatchers.any()))
                .thenReturn(new NexumSessionResult("qa-session-1", 0L));

        String body = objectMapper.writeValueAsString(Map.of(
                "name", "问答初始化项目",
                "description", "首次工作区测试",
                "scenario", "qa",
                "type", "blank",
                "source", "",
                "branch", "ignored-for-blank",
                "textModelId", textModel.getId(),
                "multimodalModelId", multimodalModel.getId(),
                "idempotencyKey", "qa-create-001"));

        String response = mockMvc.perform(post("/api/v1/projects/provision")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("READY"))
                .andExpect(jsonPath("$.data.sessionId").value("qa-session-1"))
                .andReturn().getResponse().getContentAsString();
        JsonNode provision = objectMapper.readTree(response);
        org.junit.jupiter.api.Assertions.assertEquals(
                "/projects/" + provision.path("data").path("projectId").asText()
                        + "/workspaces/" + provision.path("data").path("workspaceId").asText() + "/session",
                provision.path("data").path("sessionRoute").asText());
    }

    @Test
    void shouldPersistSelectedGitBranchForProvisionedWorkspace() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("text-" + System.nanoTime(), ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel(
                "vision-" + System.nanoTime(), ModelType.MULTIMODAL, true, PLATFORM_ID);
        org.mockito.Mockito.when(nexumSessionGateway.getOrCreate(org.mockito.ArgumentMatchers.any()))
                .thenReturn(new NexumSessionResult("git-session-1", 0L));

        String body = objectMapper.writeValueAsString(Map.of(
                "name", "分支初始化项目",
                "description", "Git 分支初始化测试",
                "scenario", "delivery",
                "type", "git",
                "source", "https://git.example.com/team/app.git",
                "branch", "release/stable",
                "textModelId", textModel.getId(),
                "multimodalModelId", multimodalModel.getId(),
                "idempotencyKey", "git-branch-create-001"));
        String response = mockMvc.perform(post("/api/v1/projects/provision")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        UUID workspaceId = UUID.fromString(objectMapper.readTree(response).path("data").path("workspaceId").asText());
        org.junit.jupiter.api.Assertions.assertEquals("release/stable", workspaceRepository.findById(workspaceId).orElseThrow().getBranch());
    }

    /**
     * 验证项目归档会级联工作区，恢复项目不会恢复工作区。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     */
    @Test
    void shouldCascadeProjectArchiveAndKeepWorkspacesArchivedAfterProjectRestore() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("text-archive", ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel("vision-archive", ModelType.MULTIMODAL, true, PLATFORM_ID);
        ProjectConfiguration project = projectRepository.saveAndFlush(new ProjectConfiguration(
                PLATFORM_ID, adminUserId, "归档级联项目", "归档测试", ProjectType.BLANK, "空白目录",
                textModel.getId(), multimodalModel.getId()));
        workspaceRepository.saveAndFlush(new WorkspaceConfiguration(
                PLATFORM_ID, project.getId(), "归档工作区一", ProjectType.BLANK,
                "无 Git 分支", "/tmp/archive-one", List.of("归档")));
        workspaceRepository.saveAndFlush(new WorkspaceConfiguration(
                PLATFORM_ID, project.getId(), "归档工作区二", ProjectType.BLANK,
                "无 Git 分支", "/tmp/archive-two", List.of("归档")));

        mockMvc.perform(post("/api/v1/projects/{id}/archive", project.getId())
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.archived").value(true));
        mockMvc.perform(put("/api/v1/projects/{id}", project.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "归档级联项目更新",
                                "description", "不应更新",
                                "type", "blank",
                                "source", "空白目录",
                                "textModelId", textModel.getId(),
                                "multimodalModelId", multimodalModel.getId())))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("PROJECT_ARCHIVED"));
        org.junit.jupiter.api.Assertions.assertTrue(projectRepository.findById(project.getId()).orElseThrow().isArchived());
        org.junit.jupiter.api.Assertions.assertTrue(workspaceRepository
                .findByPlatformIdAndProjectIdOrderByIdDesc(PLATFORM_ID, project.getId())
                .stream().allMatch(WorkspaceConfiguration::isArchived));

        mockMvc.perform(post("/api/v1/projects/{id}/restore", project.getId())
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.archived").value(false));
        org.junit.jupiter.api.Assertions.assertFalse(projectRepository.findById(project.getId()).orElseThrow().isArchived());
        org.junit.jupiter.api.Assertions.assertTrue(workspaceRepository
                .findByPlatformIdAndProjectIdOrderByIdDesc(PLATFORM_ID, project.getId())
                .stream().allMatch(WorkspaceConfiguration::isArchived));
    }

    @Test
    void shouldUpdateOnlyProjectMetadataWithoutRevalidatingExistingConfiguration() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("text-metadata-" + System.nanoTime(),
                ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel("vision-metadata-" + System.nanoTime(),
                ModelType.MULTIMODAL, true, PLATFORM_ID);
        ProjectConfiguration project = projectRepository.saveAndFlush(new ProjectConfiguration(
                PLATFORM_ID, adminUserId, "资料旧名称", "资料旧描述", ProjectType.BLANK, "",
                textModel.getId(), multimodalModel.getId()));

        mockMvc.perform(patch("/api/v1/projects/{id}/metadata", project.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "资料新名称",
                                "description", "资料新描述")))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("资料新名称"))
                .andExpect(jsonPath("$.data.description").value("资料新描述"))
                .andExpect(jsonPath("$.data.source").value(""))
                .andExpect(jsonPath("$.data.textModel.id").value(textModel.getId().toString()))
                .andExpect(jsonPath("$.data.multimodalModel.id").value(multimodalModel.getId().toString()));

        ProjectConfiguration saved = projectRepository.findById(project.getId()).orElseThrow();
        org.junit.jupiter.api.Assertions.assertEquals("资料新名称", saved.getName());
        org.junit.jupiter.api.Assertions.assertEquals("资料新描述", saved.getDescription());
        org.junit.jupiter.api.Assertions.assertEquals("", saved.getSource());
        org.junit.jupiter.api.Assertions.assertEquals(textModel.getId(), saved.getTextModelId());
        org.junit.jupiter.api.Assertions.assertEquals(multimodalModel.getId(), saved.getMultimodalModelId());
    }

    @Test
    void shouldRejectInvalidOrConflictingProjectMetadata() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("text-metadata-validation-" + System.nanoTime(),
                ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel("vision-metadata-validation-" + System.nanoTime(),
                ModelType.MULTIMODAL, true, PLATFORM_ID);
        ProjectConfiguration existing = projectRepository.saveAndFlush(new ProjectConfiguration(
                PLATFORM_ID, adminUserId, "资料占用名称", "已有描述", ProjectType.BLANK, "",
                textModel.getId(), multimodalModel.getId()));
        ProjectConfiguration project = projectRepository.saveAndFlush(new ProjectConfiguration(
                PLATFORM_ID, adminUserId, "资料待修改", "原始描述", ProjectType.BLANK, "",
                textModel.getId(), multimodalModel.getId()));

        mockMvc.perform(patch("/api/v1/projects/{id}/metadata", project.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "", "description", "不应保存")))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        mockMvc.perform(patch("/api/v1/projects/{id}/metadata", project.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", existing.getName(), "description", "不应保存")))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("CONFLICT"));

        org.junit.jupiter.api.Assertions.assertEquals("资料待修改", projectRepository.findById(project.getId()).orElseThrow().getName());
        org.junit.jupiter.api.Assertions.assertEquals("原始描述", projectRepository.findById(project.getId()).orElseThrow().getDescription());
    }

    @Test
    void shouldRejectMetadataUpdateForArchivedProject() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("text-metadata-archived-" + System.nanoTime(),
                ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel("vision-metadata-archived-" + System.nanoTime(),
                ModelType.MULTIMODAL, true, PLATFORM_ID);
        ProjectConfiguration project = projectRepository.saveAndFlush(new ProjectConfiguration(
                PLATFORM_ID, adminUserId, "归档资料项目", "归档前描述", ProjectType.BLANK, "",
                textModel.getId(), multimodalModel.getId()));
        project.archive();
        projectRepository.saveAndFlush(project);

        mockMvc.perform(patch("/api/v1/projects/{id}/metadata", project.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "归档后名称", "description", "归档后描述")))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("PROJECT_ARCHIVED"));
    }

    @Test
    void shouldPersistAFailedProvisioningAndRetryItWithoutDuplicatingResources() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("text-" + System.nanoTime(), ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel(
                "vision-" + System.nanoTime(), ModelType.MULTIMODAL, true, PLATFORM_ID);
        String body = objectMapper.writeValueAsString(Map.of(
                "name", "可恢复初始化项目",
                "description", "失败重试测试",
                "scenario", "qa",
                "type", "blank",
                "source", "",
                "textModelId", textModel.getId(),
                "multimodalModelId", multimodalModel.getId(),
                "idempotencyKey", "recoverable-create-001"));
        org.mockito.Mockito.when(nexumSessionGateway.getOrCreate(org.mockito.ArgumentMatchers.any()))
                .thenThrow(new ProjectException(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE));

        String failedResponse = mockMvc.perform(post("/api/v1/projects/provision")
                        .contentType(MediaType.APPLICATION_JSON).content(body)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("FAILED"))
                .andExpect(jsonPath("$.data.retryable").value(true))
                .andReturn().getResponse().getContentAsString();
        JsonNode failed = objectMapper.readTree(failedResponse);
        long projectCount = projectRepository.count();
        long workspaceCount = workspaceRepository.count();

        org.mockito.Mockito.reset(nexumSessionGateway);
        org.mockito.Mockito.when(nexumSessionGateway.getOrCreate(org.mockito.ArgumentMatchers.any()))
                .thenReturn(new NexumSessionResult("qa-session-retry", 3L));
        mockMvc.perform(post("/api/v1/projects/provision")
                        .contentType(MediaType.APPLICATION_JSON).content(body)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("READY"))
                .andExpect(jsonPath("$.data.sessionId").value("qa-session-retry"))
                .andExpect(jsonPath("$.data.projectId").value(failed.path("data").path("projectId").asText()))
                .andExpect(jsonPath("$.data.workspaceId").value(failed.path("data").path("workspaceId").asText()));

        org.junit.jupiter.api.Assertions.assertEquals(projectCount, projectRepository.count());
        org.junit.jupiter.api.Assertions.assertEquals(workspaceCount, workspaceRepository.count());
    }

    @Test
    void shouldRejectMissingModelBinding() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("text-" + System.nanoTime(), ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        String body = objectMapper.writeValueAsString(Map.of(
                "name", "缺少模型项目",
                "description", "",
                "type", "blank",
                "source", "空白目录",
                "textModelId", textModel.getId()));

        mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void shouldRejectDisabledOrMismatchedModel() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("text-" + System.nanoTime(), ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration disabledModel = saveModel(
                "vision-" + System.nanoTime(), ModelType.MULTIMODAL, false, PLATFORM_ID);
        String disabledBody = projectBody(textModel.getId(), disabledModel.getId());

        mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(disabledBody)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("PROJECT_MODEL_INVALID"));

        String mismatchBody = projectBody(textModel.getId(), textModel.getId());
        mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mismatchBody)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("PROJECT_MODEL_INVALID"));
    }

    @Test
    void shouldRejectModelFromAnotherPlatform() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("text-" + System.nanoTime(), ModelType.TEXT_GENERATION, true, "other-platform");
        ModelConfiguration multimodalModel = saveModel(
                "vision-" + System.nanoTime(), ModelType.MULTIMODAL, true, PLATFORM_ID);

        mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(projectBody(textModel.getId(), multimodalModel.getId()))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("NOT_FOUND"));
    }

    @Test
    void shouldRejectDuplicateProjectNameWithinPlatform() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("text-" + System.nanoTime(), ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel(
                "vision-" + System.nanoTime(), ModelType.MULTIMODAL, true, PLATFORM_ID);
        String body = objectMapper.writeValueAsString(Map.of(
                "name", "同名项目",
                "description", "重复创建测试",
                "type", "blank",
                "source", "空白目录",
                "textModelId", textModel.getId(),
                "multimodalModelId", multimodalModel.getId()));

        mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("CONFLICT"));
    }

    /**
     * 验证未归档项目不能执行逻辑删除。
     *
     * @throws Exception MockMvc 请求失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-10
     */
    @Test
    void shouldRejectDeletingActiveProject() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("text-active-delete", ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel(
                "vision-active-delete", ModelType.MULTIMODAL, true, PLATFORM_ID);
        ProjectConfiguration project = projectRepository.saveAndFlush(new ProjectConfiguration(
                PLATFORM_ID, adminUserId, "active-delete-guard", "删除保护", ProjectType.BLANK, "空白目录",
                textModel.getId(), multimodalModel.getId()));

        mockMvc.perform(delete("/api/v1/projects/{id}", project.getId())
                        .header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("PROJECT_ARCHIVE_REQUIRED"));

        org.junit.jupiter.api.Assertions.assertTrue(
                projectRepository.findById(project.getId()).isPresent());
    }

    /**
     * 验证已归档项目逻辑删除后可保留历史并复用名称。
     *
     * @throws Exception MockMvc 请求失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-10
     */
    @Test
    void shouldLogicallyDeleteArchivedProjectAndAllowSameName() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("text-reusable-name", ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel(
                "vision-reusable-name", ModelType.MULTIMODAL, true, PLATFORM_ID);
        ProjectConfiguration project = projectRepository.saveAndFlush(new ProjectConfiguration(
                PLATFORM_ID, adminUserId, "reusable-name", "可复用名称", ProjectType.BLANK, "空白目录",
                textModel.getId(), multimodalModel.getId()));
        WorkspaceConfiguration workspace = workspaceRepository.saveAndFlush(new WorkspaceConfiguration(
                PLATFORM_ID, project.getId(), "保留工作区", ProjectType.BLANK,
                "无 Git 分支", "/tmp/reusable-workspace", List.of("保留")));
        ProjectProvisioning provisioning = new ProjectProvisioning(
                PLATFORM_ID, "deleted-project-provisioning", "deleted-project-fingerprint");
        provisioning.checkpoint(ProjectProvisioningStatus.PROJECT_CREATED, project.getId(), workspace.getId());
        projectProvisioningRepository.saveAndFlush(provisioning);

        mockMvc.perform(post("/api/v1/projects/{id}/archive", project.getId())
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/v1/projects/{id}", project.getId())
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());

        ProjectConfiguration deleted = projectRepository.findById(project.getId()).orElseThrow();
        org.junit.jupiter.api.Assertions.assertTrue(deleted.isDeleted());
        org.junit.jupiter.api.Assertions.assertTrue(
                workspaceRepository.findById(workspace.getId()).isPresent());
        mockMvc.perform(get("/api/v1/projects/{id}", project.getId())
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/projects/{id}/provisioning", project.getId())
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/projects/{id}/restore", project.getId())
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());

        String body = objectMapper.writeValueAsString(Map.of(
                "name", "reusable-name",
                "description", "同名复用",
                "type", "blank",
                "source", "空白目录",
                "textModelId", textModel.getId(),
                "multimodalModelId", multimodalModel.getId()));
        String response = mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        UUID recreatedId = UUID.fromString(objectMapper.readTree(response).path("data").path("id").asText());
        org.junit.jupiter.api.Assertions.assertNotEquals(project.getId(), recreatedId);
    }

    @Test
    void shouldProtectModelsReferencedByProject() throws Exception {
        String token = login("admin");
        ModelConfiguration textModel = saveModel("text-" + System.nanoTime(), ModelType.TEXT_GENERATION, true, PLATFORM_ID);
        ModelConfiguration multimodalModel = saveModel(
                "vision-" + System.nanoTime(), ModelType.MULTIMODAL, true, PLATFORM_ID);
        mockMvc.perform(post("/api/v1/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(projectBody(textModel.getId(), multimodalModel.getId()))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/v1/models/{id}", textModel.getId())
                        .header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("CONFLICT"));
    }

    @Test
    void shouldCreateAndValidatePlatformRootBeforeSavingSettings() throws Exception {
        String token = login("admin");
        Path root = Path.of(System.getProperty("java.io.tmpdir"), "nexum-settings-" + System.nanoTime());
        String body = objectMapper.writeValueAsString(Map.of(
                "rootDirectory", root.toString(),
                "runtime", "docker",
                "cpuQuota", 16,
                "memoryQuota", 64,
                "storageQuota", 500));

        mockMvc.perform(put("/api/v1/platform/settings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rootDirectory").value(root.toAbsolutePath().normalize().toString()));
        org.junit.jupiter.api.Assertions.assertTrue(Files.isDirectory(root));
        mockMvc.perform(get("/api/v1/platform/settings")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rootDirectory").value(root.toAbsolutePath().normalize().toString()));

        Path file = Files.createTempFile("nexum-root-file-", ".tmp");
        String invalidBody = objectMapper.writeValueAsString(Map.of(
                "rootDirectory", file.toString(),
                "runtime", "docker",
                "cpuQuota", 16,
                "memoryQuota", 64,
                "storageQuota", 500));
        mockMvc.perform(put("/api/v1/platform/settings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("ROOT_UNAVAILABLE"));
    }

    private String projectBody(UUID textModelId, UUID multimodalModelId) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "name", "绑定校验项目-" + System.nanoTime(),
                "description", "模型绑定测试",
                "type", "git",
                "source", "https://git.example.com/test.git",
                "textModelId", textModelId,
                "multimodalModelId", multimodalModelId));
    }

    private ModelConfiguration saveModel(
            String model, ModelType type, boolean enabled, String platformId) {
        ModelConfigurationDraft draft = new ModelConfigurationDraft(
                model, ModelServiceSource.COMPANY_GATEWAY, model, type, 65536,
                List.of(ModelCapability.TEXT_INPUT), "测试模型", enabled,
                "http://localhost:9000/v1", "");
        return modelRepository.saveAndFlush(new ModelConfiguration(platformId, draft, "[]", null));
    }

    private PlatformUser saveUser(String username, String displayName) {
        return userRepository.saveAndFlush(new PlatformUser(
                PLATFORM_ID, username, passwordEncoder.encode(PASSWORD), displayName,
                null, UserStatus.ENABLED));
    }

    private String login(String username) throws Exception {
        String captcha = mockMvc.perform(get("/api/v1/auth/captcha"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String captchaId = objectMapper.readTree(captcha).path("data").path("captchaId").asText();
        String body = PasswordEncryptionTestSupport.loginJson(
                passwordEncryptionService.publicKey(), username, PASSWORD, captchaId);
        String response = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).path("data").path("accessToken").asText();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
