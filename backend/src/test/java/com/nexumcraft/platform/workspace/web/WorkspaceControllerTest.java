package com.nexumcraft.platform.workspace.web;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.auth.PasswordEncryptionTestSupport;
import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.auth.repository.UserSessionRepository;
import com.nexumcraft.platform.auth.service.CaptchaCodeGenerator;
import com.nexumcraft.platform.auth.service.PasswordEncryptionService;
import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.model.domain.ModelCapability;
import com.nexumcraft.platform.model.domain.ModelConfiguration;
import com.nexumcraft.platform.model.domain.ModelConfigurationDraft;
import com.nexumcraft.platform.model.domain.ModelServiceSource;
import com.nexumcraft.platform.model.domain.ModelType;
import com.nexumcraft.platform.model.repository.ModelConfigurationRepository;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.organization.domain.Permission;
import com.nexumcraft.platform.organization.domain.Role;
import com.nexumcraft.platform.organization.domain.RolePermission;
import com.nexumcraft.platform.organization.domain.UserRole;
import com.nexumcraft.platform.organization.repository.PermissionRepository;
import com.nexumcraft.platform.organization.repository.RolePermissionRepository;
import com.nexumcraft.platform.organization.repository.RoleRepository;
import com.nexumcraft.platform.organization.repository.UserRoleRepository;
import com.nexumcraft.platform.organization.security.MenuPermissionCatalog;
import com.nexumcraft.platform.workspace.repository.WorkspaceSnapshotRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceSyncEntryRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceTaskRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceBlobObjectRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.service.WorkspaceCheckpointService;
import com.nexumcraft.platform.session.domain.SessionBinding;
import com.nexumcraft.platform.session.repository.SessionBindingRepository;
import com.nexumcraft.platform.session.service.NexumSessionGateway;
import com.nexumcraft.platform.project.domain.ProjectScenario;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncEntry;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncOperation;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 验证工作区、任务和快照的持久化 REST 契约。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WorkspaceControllerTest {
    private static final String PLATFORM_ID = "test-platform";
    private static final String PASSWORD = "correct-password";
    private UUID adminUserId;

    @TempDir
    static Path workspaceRoot;

    @DynamicPropertySource
    static void registerWorkspaceRoot(DynamicPropertyRegistry registry) {
        registry.add("nexum.root-directory", () -> workspaceRoot.toString());
        registry.add("nexum.root-directory", () -> workspaceRoot.toString());
    }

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
    private WorkspaceRepository workspaceRepository;

    @Autowired
    private WorkspaceTaskRepository taskRepository;

    @Autowired
    private WorkspaceSnapshotRepository snapshotRepository;

    @Autowired
    private WorkspaceSyncEntryRepository syncEntryRepository;

    @Autowired
    private WorkspaceVersionRepository versionRepository;

    @Autowired
    private WorkspaceBlobObjectRepository blobObjectRepository;

    @Autowired
    private WorkspaceCheckpointService checkpointService;

    @Autowired
    private SessionBindingRepository sessionBindingRepository;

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

    @BeforeEach
    void prepareData() {
        org.mockito.Mockito.when(captchaCodeGenerator.generate()).thenReturn("ABCD");
        sessionRepository.deleteAll();
        sessionBindingRepository.deleteAll();
        snapshotRepository.deleteAll();
        taskRepository.deleteAll();
        versionRepository.deleteAll();
        blobObjectRepository.deleteAll();
        workspaceRepository.deleteAll();
        projectRepository.deleteAll();
        modelRepository.deleteAll();
        rolePermissionRepository.deleteAll();
        userRoleRepository.deleteAll();
        userRepository.deleteAll();
        permissionRepository.deleteAll();
        roleRepository.deleteAll();

        PlatformUser admin = userRepository.saveAndFlush(new PlatformUser(
                PLATFORM_ID, "admin", passwordEncoder.encode(PASSWORD), "平台管理员",
                null, UserStatus.ENABLED));
        adminUserId = admin.getId();
        Role role = roleRepository.saveAndFlush(new Role(
                PLATFORM_ID, "workspace-admin", "工作区管理员", "工作区测试角色", false));
        Permission permission = permissionRepository.saveAndFlush(new Permission(
                PLATFORM_ID, "platform:user:manage", "平台管理", "工作区测试权限"));
        Permission menuPermission = permissionRepository.saveAndFlush(new Permission(
                PLATFORM_ID, MenuPermissionCatalog.PROJECTS, "项目", "项目菜单"));
        userRoleRepository.saveAndFlush(new UserRole(PLATFORM_ID, admin.getId(), role.getId()));
        rolePermissionRepository.saveAndFlush(
                new RolePermission(PLATFORM_ID, role.getId(), permission.getId()));
        rolePermissionRepository.saveAndFlush(
                new RolePermission(PLATFORM_ID, role.getId(), menuPermission.getId()));
        saveProject("主项目", PLATFORM_ID);
    }

    @Test
    void shouldCreateListCloneAndDeleteWorkspaceWithinProject() throws Exception {
        String token = login("admin");
        UUID projectId = projectRepository.findAll().getFirst().getId();
        String body = objectMapper.writeValueAsString(Map.of(
                "projectId", projectId,
                "name", "主线开发",
                "branch", "develop",
                "tags", List.of("主线", "开发")));

        String response = mockMvc.perform(post("/api/v1/workspaces")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.projectId").value(projectId.toString()))
                .andExpect(jsonPath("$.data.status").value("ready"))
                .andExpect(jsonPath("$.data.agentTask.status").value("queued"))
                .andReturn().getResponse().getContentAsString();
        JsonNode workspace = objectMapper.readTree(response);
        String workspaceId = workspace.path("data").path("id").asText();
        Path workspacePath = Path.of(workspace.path("data").path("path").asText());
        org.junit.jupiter.api.Assertions.assertTrue(Files.isDirectory(workspacePath));
        UUID workspaceUuid = UUID.fromString(workspaceId);
        sessionBindingRepository.saveAndFlush(new SessionBinding(
                PLATFORM_ID, projectId, workspaceUuid, ProjectScenario.DELIVERY,
                "runtime-workspace-session", TestIds.id(3L), TestIds.id(4L), "{}", 0L));

        mockMvc.perform(get("/api/v1/workspaces").param("projectId", projectId.toString())
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(workspaceId));

        mockMvc.perform(get("/api/v1/workspaces/{id}/branches", workspaceId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("WORKSPACE_GIT_ONLY"));

        mockMvc.perform(post("/api/v1/workspaces/{id}/clone", workspaceId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"主线开发副本\",\"branch\":\"develop\"}")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("主线开发副本"))
                .andExpect(jsonPath("$.data.branch").value("无 Git 分支"));

        mockMvc.perform(delete("/api/v1/workspaces/{id}", workspaceId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmation\":\"DELETE_WORKSPACE\"}")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
        org.mockito.Mockito.verify(nexumSessionGateway).delete("runtime-workspace-session");
        org.junit.jupiter.api.Assertions.assertTrue(
                sessionBindingRepository.findByPlatformIdAndWorkspaceId(PLATFORM_ID, workspaceUuid).isEmpty());
        mockMvc.perform(get("/api/v1/workspaces/{id}", workspaceId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldRequireExplicitConfirmationBeforeDeletingWorkspace() throws Exception {
        String token = login("admin");
        UUID projectId = projectRepository.findAll().getFirst().getId();
        String workspaceId = createWorkspaceId(token, projectId, "删除确认工作区");
        Path workspacePath = Path.of(workspaceRepository.findById(UUID.fromString(workspaceId)).orElseThrow().getPath());

        mockMvc.perform(delete("/api/v1/workspaces/{id}", workspaceId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmation\":\"DELETE_PROJECT\"}")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        org.junit.jupiter.api.Assertions.assertTrue(workspaceRepository.findById(UUID.fromString(workspaceId)).isPresent());
        org.junit.jupiter.api.Assertions.assertTrue(Files.isDirectory(workspacePath));
    }

    @Test
    void shouldProtectWorkspaceWhileDeletionIsInProgress() throws Exception {
        String token = login("admin");
        UUID projectId = projectRepository.findAll().getFirst().getId();
        String workspaceId = createWorkspaceId(token, projectId, "删除中工作区");
        WorkspaceConfiguration workspace = workspaceRepository.findById(UUID.fromString(workspaceId)).orElseThrow();
        workspace.markDeleting();
        workspaceRepository.saveAndFlush(workspace);

        mockMvc.perform(get("/api/v1/workspaces/{id}/branches", workspaceId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("WORKSPACE_DELETING"));
    }

    /**
     * 验证专用重命名接口返回更新后的工作区名称。
     *
     * @throws Exception MockMvc 请求失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-14
     */
    @Test
    void shouldRenameWorkspaceThroughDedicatedEndpoint() throws Exception {
        String token = login("admin");
        UUID projectId = projectRepository.findAll().getFirst().getId();
        String workspaceId = createWorkspaceId(token, projectId, "原工作区");

        mockMvc.perform(patch("/api/v1/workspaces/{id}/name", workspaceId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"重命名工作区\"}")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(workspaceId))
                .andExpect(jsonPath("$.data.name").value("重命名工作区"));
    }

    /**
     * 验证空白名称被服务端参数校验拒绝。
     *
     * @throws Exception MockMvc 请求失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-14
     */
    @Test
    void shouldRejectBlankWorkspaceNameWhenRenaming() throws Exception {
        String token = login("admin");
        UUID projectId = projectRepository.findAll().getFirst().getId();
        String workspaceId = createWorkspaceId(token, projectId, "原工作区");

        mockMvc.perform(patch("/api/v1/workspaces/{id}/name", workspaceId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"   \"}")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    /**
     * 验证同项目重复名称被服务端冲突校验拒绝。
     *
     * @throws Exception MockMvc 请求失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-14
     */
    @Test
    void shouldRejectDuplicateWorkspaceNameWhenRenaming() throws Exception {
        String token = login("admin");
        UUID projectId = projectRepository.findAll().getFirst().getId();
        createWorkspaceId(token, projectId, "已占用名称");
        String workspaceId = createWorkspaceId(token, projectId, "原工作区");

        mockMvc.perform(patch("/api/v1/workspaces/{id}/name", workspaceId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"已占用名称\"}")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("CONFLICT"));

        mockMvc.perform(get("/api/v1/workspaces/{id}", workspaceId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("原工作区"));
    }

    /**
     * 验证不存在的工作区不会泄露资源详情。
     *
     * @throws Exception MockMvc 请求失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-14
     */
    @Test
    void shouldNotExposeMissingWorkspaceWhenRenaming() throws Exception {
        String token = login("admin");

        mockMvc.perform(patch("/api/v1/workspaces/{id}/name", TestIds.id(999998L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"新名称\"}")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("NOT_FOUND"));
    }

    /**
     * 创建工作区并提取其标识供重命名测试使用。
     *
     * @param token Access Token
     * @param projectId 项目标识
     * @param name 工作区名称
     * @return 工作区标识
     * @throws Exception MockMvc 请求失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-14
     */
    private String createWorkspaceId(String token, UUID projectId, String name) throws Exception {
        return objectMapper.readTree(createWorkspace(token, projectId, name))
                .path("data").path("id").asText();
    }

    @Test
    void shouldListRemoteBranchesForGitWorkspace() throws Exception {
        String token = login("admin");
        ProjectConfiguration project = saveGitProject("Git 分支项目", PLATFORM_ID);
        JsonNode workspace = objectMapper.readTree(createWorkspace(token, project.getId(), "Git 主工作区"));
        Path gitRoot = Path.of(workspace.path("data").path("path").asText()).resolve("git");
        runGit(gitRoot, "init");
        Files.writeString(gitRoot.resolve("README.md"), "branch test\n");
        runGit(gitRoot, "add", "README.md");
        runGit(gitRoot, "-c", "user.email=test@example.com", "-c", "user.name=Test", "commit", "-m", "init");
        runGit(gitRoot, "branch", "-M", "main");
        runGit(gitRoot, "update-ref", "refs/remotes/origin/main", "HEAD");
        runGit(gitRoot, "update-ref", "refs/remotes/origin/develop", "HEAD");

        mockMvc.perform(get("/api/v1/workspaces/{id}/branches", workspace.path("data").path("id").asText())
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available").value(true))
                .andExpect(jsonPath("$.data.currentBranch").value("main"))
                .andExpect(jsonPath("$.data.branches").value(org.hamcrest.Matchers.containsInAnyOrder(
                        "origin/main", "origin/develop")))
                .andExpect(jsonPath("$.data.branches").value(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.containsString("HEAD")))));

        mockMvc.perform(post("/api/v1/workspaces/{id}/clone", workspace.path("data").path("id").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"无效分支副本\",\"branch\":\"origin/missing\"}")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("WORKSPACE_BRANCH_INVALID"));

        String cloneResponse = mockMvc.perform(post("/api/v1/workspaces/{id}/clone", workspace.path("data").path("id").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Git 分支副本\",\"branch\":\"origin/develop\"}")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.branch").value("origin/develop"))
                .andReturn().getResponse().getContentAsString();
        Path cloneGitRoot = Path.of(objectMapper.readTree(cloneResponse).path("data").path("path").asText()).resolve("git");
        org.junit.jupiter.api.Assertions.assertFalse(Files.exists(cloneGitRoot.resolve("README.md")),
                "Git Fork should let the session model clone source code into the new workspace");
    }

    @Test
    void shouldCloneGitWorkspaceAsLocalCopyWhenProjectSourceIsMissing() throws Exception {
        String token = login("admin");
        ProjectConfiguration project = saveGitProject("无来源 Git 项目", PLATFORM_ID);
        project.updateFields(project.getName(), project.getDescription(), ProjectType.GIT, "",
                project.getTextModelId(), project.getMultimodalModelId());
        projectRepository.saveAndFlush(project);
        JsonNode workspace = objectMapper.readTree(createWorkspace(token, project.getId(), "本地代码工作区"));
        Path sourcePath = Path.of(workspace.path("data").path("path").asText());
        Files.writeString(sourcePath.resolve("git").resolve("README.md"), "local source\n");

        String cloneResponse = mockMvc.perform(post("/api/v1/workspaces/{id}/clone", workspace.path("data").path("id").asText())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"本地代码副本\"}")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.branch").value("无 Git 分支"))
                .andReturn().getResponse().getContentAsString();

        Path cloneGitRoot = Path.of(objectMapper.readTree(cloneResponse).path("data").path("path").asText()).resolve("git");
        org.junit.jupiter.api.Assertions.assertEquals("local source\n",
                Files.readString(cloneGitRoot.resolve("README.md")));
    }

    @Test
    void shouldPersistTaskTransitionsAndRestoreSnapshot() throws Exception {
        String token = login("admin");
        UUID projectId = projectRepository.findAll().getFirst().getId();
        JsonNode workspace = objectMapper.readTree(createWorkspace(token, projectId, "快照实验"));
        String workspaceId = workspace.path("data").path("id").asText();
        String taskId = workspace.path("data").path("agentTask").path("id").asText();

        mockMvc.perform(post("/api/v1/workspaces/{workspaceId}/tasks/{taskId}/cancel", workspaceId, taskId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.agentTask.status").value("cancelled"));
        mockMvc.perform(post("/api/v1/workspaces/{workspaceId}/tasks/{taskId}/retry", workspaceId, taskId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.agentTask.status").value("queued"));

        String snapshotResponse = mockMvc.perform(post("/api/v1/workspaces/{id}/snapshots", workspaceId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"初始化快照\"}")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("初始化快照"))
                .andReturn().getResponse().getContentAsString();
        String snapshotId = objectMapper.readTree(snapshotResponse).path("data").path("id").asText();
        mockMvc.perform(get("/api/v1/workspaces/{id}/snapshots", workspaceId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].name").value("初始化快照"));
        mockMvc.perform(post("/api/v1/workspaces/{workspaceId}/snapshots/{snapshotId}/restore", workspaceId, snapshotId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk());
    }

    /**
     * 验证工作区归档后不可进入，恢复后重新可用。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     */
    @Test
    void shouldArchiveAndRestoreWorkspaceOnlyWhenProjectIsActive() throws Exception {
        String token = login("admin");
        UUID projectId = projectRepository.findAll().getFirst().getId();
        JsonNode workspace = objectMapper.readTree(createWorkspace(token, projectId, "可恢复归档工作区"));
        String workspaceId = workspace.path("data").path("id").asText();

        mockMvc.perform(post("/api/v1/workspaces/{id}/archive", workspaceId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.archived").value(true));
        mockMvc.perform(get("/api/v1/workspaces/{id}", workspaceId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.archived").value(true));

        mockMvc.perform(post("/api/v1/workspaces/{id}/restore", workspaceId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.archived").value(false));

        ProjectConfiguration project = projectRepository.findById(projectId).orElseThrow();
        project.archive();
        projectRepository.saveAndFlush(project);
        mockMvc.perform(post("/api/v1/workspaces/{id}/restore", workspaceId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("PROJECT_ARCHIVED"));
    }

    @Test
    void shouldRejectWorkspaceOutsideCurrentPlatform() throws Exception {
        String token = login("admin");
        mockMvc.perform(post("/api/v1/workspaces")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":\"" + TestIds.id(999999L)
                                + "\",\"name\":\"越界工作区\",\"branch\":\"main\",\"tags\":[]}")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("NOT_FOUND"));
    }

    @Test
    void shouldExposeSyncStatusAndRetryOnlyFailedScope() throws Exception {
        String token = login("admin");
        UUID projectId = projectRepository.findAll().getFirst().getId();
        JsonNode workspace = objectMapper.readTree(createWorkspace(token, projectId, "同步状态工作区"));
        UUID workspaceId = UUID.fromString(workspace.path("data").path("id").asText());
        WorkspaceSyncEntry failed = WorkspaceSyncEntry.create(
                PLATFORM_ID, workspaceId, "references", WorkspaceSyncOperation.DELETE,
                "old.md", null);
        failed.markUploading();
        failed.markFailed();
        syncEntryRepository.saveAndFlush(failed);

        mockMvc.perform(get("/api/v1/workspaces/{id}/sync-status", workspaceId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].scopeDir").value("references"))
                .andExpect(jsonPath("$.data[0].state").value("failed"))
                .andExpect(jsonPath("$.data[0].failedCount").value(1))
                .andExpect(jsonPath("$.data[1].state").value("synced"));

        mockMvc.perform(post("/api/v1/workspaces/{id}/sync-retry", workspaceId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scopeDir\":\"references\"}")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.scopeDir").value("references"))
                .andExpect(jsonPath("$.data.retriedCount").value(1))
                .andExpect(jsonPath("$.data.status.state").value("syncing"));
    }

    @Test
    void shouldUploadMultipleWorkspaceMaterialsIntoRawReferencesAndEnqueueSync() throws Exception {
        String token = login("admin");
        UUID projectId = projectRepository.findAll().getFirst().getId();
        String workspaceId = createWorkspaceId(token, projectId, "资料上传工作区");

        mockMvc.perform(multipart("/api/v1/workspaces/{id}/materials", workspaceId)
                        .file(new MockMultipartFile("files", "需求.md", "text/markdown", "需求内容".getBytes()))
                        .file(new MockMultipartFile("files", "接口.csv", "text/csv", "id,name".getBytes()))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.uploadedCount").value(2))
                .andExpect(jsonPath("$.data.failedCount").value(0))
                .andExpect(jsonPath("$.data.files[0].status").value("UPLOADED"))
                .andExpect(jsonPath("$.data.files[0].path").value("references/raw/需求.md"))
                .andExpect(jsonPath("$.data.files[1].path").value("references/raw/接口.csv"));

        UUID id = UUID.fromString(workspaceId);
        Path raw = Path.of(workspaceRepository.findById(id).orElseThrow().getPath())
                .resolve("references/raw");
        org.junit.jupiter.api.Assertions.assertEquals("需求内容", Files.readString(raw.resolve("需求.md")));
        org.junit.jupiter.api.Assertions.assertEquals(2,
                syncEntryRepository.findByPlatformIdAndWorkspaceIdAndScopeDirAndStatusOrderByCreatedAtAsc(
                        PLATFORM_ID, id, "references", com.nexumcraft.platform.workspace.domain.WorkspaceSyncStatus.PENDING)
                        .size());

        mockMvc.perform(get("/api/v1/workspaces/{id}/materials", workspaceId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].filename").value("接口.csv"))
                .andExpect(jsonPath("$.data[0].path").value("references/raw/接口.csv"))
                .andExpect(jsonPath("$.data[1].filename").value("需求.md"));
    }

    @Test
    void shouldNotExposeTerminalUploadEndpoint() throws Exception {
        String token = login("admin");
        UUID projectId = projectRepository.findAll().getFirst().getId();
        String workspaceId = createWorkspaceId(token, projectId, "终端上传已移除工作区");

        mockMvc.perform(multipart("/api/v1/workspaces/{id}/terminal/upload", workspaceId)
                        .file(new MockMultipartFile("file", "demo.txt", "text/plain", "demo".getBytes()))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());
    }

    @Test
    void shouldReturnNotFoundForSyncStatusOutsideCurrentPlatform() throws Exception {
        String token = login("admin");

        mockMvc.perform(get("/api/v1/workspaces/{id}/sync-status", TestIds.id(999998L))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("NOT_FOUND"));
    }

    @Test
    void shouldCreateListDetailAndDeleteManualVersion() throws Exception {
        String token = login("admin");
        UUID projectId = projectRepository.findAll().getFirst().getId();
        JsonNode workspace = objectMapper.readTree(createWorkspace(token, projectId, "版本生命周期工作区"));
        UUID workspaceId = UUID.fromString(workspace.path("data").path("id").asText());
        Path workspacePath = Path.of(workspace.path("data").path("path").asText());
        checkpointService.checkpoint(PLATFORM_ID, workspaceId, "references",
                workspacePath.resolve("references"));
        Files.writeString(workspacePath.resolve("references").resolve("需求.md"), "v2");

        String created = mockMvc.perform(post("/api/v1/workspaces/{id}/versions", workspaceId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scopeDir\":\"references\",\"label\":\"第二版\"}")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.kind").value("manual"))
                .andExpect(jsonPath("$.data.versionNo").value(2))
                .andReturn().getResponse().getContentAsString();
        String manualId = objectMapper.readTree(created).path("data").path("id").asText();

        mockMvc.perform(get("/api/v1/workspaces/{id}/versions", workspaceId)
                        .param("scopeDir", "references")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.items[0].kind").value("manual"));
        String versions = mockMvc.perform(get("/api/v1/workspaces/{id}/versions", workspaceId)
                        .param("scopeDir", "references")
                        .header("Authorization", bearer(token)))
                .andReturn().getResponse().getContentAsString();
        String baselineId = objectMapper.readTree(versions).path("data").path("items")
                .get(1).path("id").asText();
        mockMvc.perform(get("/api/v1/workspaces/{workspaceId}/versions/{versionId}", workspaceId, manualId)
                        .param("size", "10")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version.id").value(manualId))
                .andExpect(jsonPath("$.data.files[0].path").value("需求.md"));
        mockMvc.perform(post("/api/v1/workspaces/{workspaceId}/versions/{versionId}/restore",
                        workspaceId, baselineId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"snapshotCurrent\":false}")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.restoredVersionId").value(baselineId))
                .andExpect(jsonPath("$.data.overwrittenFileCount").value(1))
                .andExpect(jsonPath("$.data.checkpointScheduled").value(true));
        org.junit.jupiter.api.Assertions.assertFalse(Files.exists(
                workspacePath.resolve("references").resolve("需求.md")));
        mockMvc.perform(delete("/api/v1/workspaces/{workspaceId}/versions/{versionId}",
                        workspaceId, manualId).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
    }

    @Test
    void shouldCompareVersionsAndLiveWorkspaceWithPagedDiff() throws Exception {
        String token = login("admin");
        UUID projectId = projectRepository.findAll().getFirst().getId();
        JsonNode workspace = objectMapper.readTree(createWorkspace(token, projectId, "版本差异工作区"));
        UUID workspaceId = UUID.fromString(workspace.path("data").path("id").asText());
        Path workspacePath = Path.of(workspace.path("data").path("path").asText());
        Path references = workspacePath.resolve("references");
        Files.writeString(references.resolve("需求.md"), "第一版\n");
        mockMvc.perform(post("/api/v1/workspaces/{id}/versions", workspaceId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scopeDir\":\"references\",\"label\":\"初始化\"}")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("NO_CHANGES"));
        Files.writeString(references.resolve("需求.md"), "第一版\n第二版\n");
        Files.writeString(references.resolve("新增.txt"), "新增\n");

        mockMvc.perform(post("/api/v1/workspaces/{id}/versions", workspaceId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scopeDir\":\"references\",\"label\":\"差异版本\"}")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.versionNo").value(2));

        mockMvc.perform(get("/api/v1/workspaces/{workspaceId}/diff", workspaceId)
                        .param("scopeDir", "references")
                        .param("from", "v1")
                        .param("to", "v2")
                        .param("size", "1")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.items[0].path").value("新增.txt"))
                .andExpect(jsonPath("$.data.items[0].changeType").value("added"));

        mockMvc.perform(get("/api/v1/workspaces/{workspaceId}/diff/file", workspaceId)
                        .param("scopeDir", "references")
                        .param("from", "v1")
                        .param("to", "v2")
                        .param("path", "需求.md")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fromContent").value("第一版\n"))
                .andExpect(jsonPath("$.data.toContent").value("第一版\n第二版\n"))
                .andExpect(jsonPath("$.data.binary").value(false));

        Files.writeString(references.resolve("需求.md"), "第三版\n");
        mockMvc.perform(get("/api/v1/workspaces/{workspaceId}/diff", workspaceId)
                        .param("scopeDir", "references")
                        .param("from", "v2")
                        .param("to", "current")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.items[0].changeType").value("modified"));

        mockMvc.perform(get("/api/v1/workspaces/{workspaceId}/diff/file", workspaceId)
                        .param("scopeDir", "references")
                        .param("from", "v1")
                        .param("to", "v2")
                        .param("path", "../secret.txt")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/v1/workspaces/{workspaceId}/diff", TestIds.id(999997L))
                        .param("scopeDir", "references")
                        .param("from", "v1")
                        .param("to", "v2")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("NOT_FOUND"));
    }

    @Test
    void shouldRecoverMissingWorkspaceFromCheckpointAndRemainIdempotent() throws Exception {
        String token = login("admin");
        UUID projectId = projectRepository.findAll().getFirst().getId();
        JsonNode workspace = objectMapper.readTree(createWorkspace(token, projectId, "灾备恢复工作区"));
        UUID workspaceId = UUID.fromString(workspace.path("data").path("id").asText());
        Path workspacePath = Path.of(workspace.path("data").path("path").asText());
        Path references = workspacePath.resolve("references");
        Files.writeString(references.resolve("恢复.md"), "来自 checkpoint\n");

        mockMvc.perform(post("/api/v1/workspaces/{id}/versions", workspaceId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scopeDir\":\"references\"}")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("NO_CHANGES"));
        checkpointService.checkpoint(PLATFORM_ID, workspaceId, "references", references);
        try (var paths = Files.walk(workspacePath)) {
            paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (java.io.IOException exception) {
                    throw new RuntimeException(exception);
                }
            });
        }

        mockMvc.perform(post("/api/v1/workspaces/{workspaceId}/recover", workspaceId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("recovered"))
                .andExpect(jsonPath("$.data.workspaceStatus").value("ready"))
                .andExpect(jsonPath("$.data.restoredFileCount").value(1));
        org.junit.jupiter.api.Assertions.assertEquals("来自 checkpoint\n",
                Files.readString(workspacePath.resolve("references/恢复.md")));

        mockMvc.perform(post("/api/v1/workspaces/{workspaceId}/recover", workspaceId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("not_required"));
        mockMvc.perform(post("/api/v1/workspaces/{workspaceId}/recover", TestIds.id(999996L))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("NOT_FOUND"));
    }

    private String createWorkspace(String token, UUID projectId, String name) throws Exception {
        return mockMvc.perform(post("/api/v1/workspaces")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "projectId", projectId,
                                "name", name,
                                "branch", "main",
                                "tags", List.of("测试"))))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
    }

    private void runGit(Path directory, String... arguments) throws Exception {
        List<String> command = new java.util.ArrayList<>();
        command.add("git");
        command.add("-C");
        command.add(directory.toString());
        command.addAll(List.of(arguments));
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        if (process.waitFor() != 0) throw new IllegalStateException("git test command failed");
    }

    private ProjectConfiguration saveGitProject(String name, String platformId) {
        ModelConfiguration text = modelRepository.saveAndFlush(new ModelConfiguration(
                platformId, new ModelConfigurationDraft(
                        "text-" + name, ModelServiceSource.COMPANY_GATEWAY, "text-" + name,
                        ModelType.TEXT_GENERATION, 65536, List.of(ModelCapability.TEXT_INPUT),
                        "文本模型", true, "http://localhost:9000/v1", ""), "[]", null));
        ModelConfiguration multimodal = modelRepository.saveAndFlush(new ModelConfiguration(
                platformId, new ModelConfigurationDraft(
                        "vision-" + name, ModelServiceSource.COMPANY_GATEWAY, "vision-" + name,
                        ModelType.MULTIMODAL, 65536, List.of(ModelCapability.IMAGE_INPUT),
                        "多模态模型", true, "http://localhost:9000/v1", ""), "[]", null));
        return projectRepository.saveAndFlush(new ProjectConfiguration(
                platformId, adminUserId, name, "Git 工作区测试项目", ProjectType.GIT, "https://git.example.com/team/app.git",
                text.getId(), multimodal.getId()));
    }

    private ProjectConfiguration saveProject(String name, String platformId) {
        ModelConfiguration text = modelRepository.saveAndFlush(new ModelConfiguration(
                platformId, new ModelConfigurationDraft(
                        "text-" + name, ModelServiceSource.COMPANY_GATEWAY, "text-" + name,
                        ModelType.TEXT_GENERATION, 65536, List.of(ModelCapability.TEXT_INPUT),
                        "文本模型", true, "http://localhost:9000/v1", ""), "[]", null));
        ModelConfiguration multimodal = modelRepository.saveAndFlush(new ModelConfiguration(
                platformId, new ModelConfigurationDraft(
                        "vision-" + name, ModelServiceSource.COMPANY_GATEWAY, "vision-" + name,
                        ModelType.MULTIMODAL, 65536, List.of(ModelCapability.IMAGE_INPUT),
                        "多模态模型", true, "http://localhost:9000/v1", ""), "[]", null));
        return projectRepository.saveAndFlush(new ProjectConfiguration(
                platformId, adminUserId, name, "工作区测试项目", ProjectType.BLANK, "空白目录",
                text.getId(), multimodal.getId()));
    }

    private PlatformUser saveUser(String username) {
        return userRepository.saveAndFlush(new PlatformUser(
                PLATFORM_ID, username, passwordEncoder.encode(PASSWORD), "平台管理员",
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
