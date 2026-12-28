package com.nexumcraft.platform.dashboard.web;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.auth.PasswordEncryptionTestSupport;
import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.auth.repository.UserSessionRepository;
import com.nexumcraft.platform.auth.service.CaptchaCodeGenerator;
import com.nexumcraft.platform.auth.service.PasswordEncryptionService;
import com.nexumcraft.platform.audit.domain.AuditLog;
import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import com.nexumcraft.platform.model.domain.ModelCapability;
import com.nexumcraft.platform.model.domain.ModelConfiguration;
import com.nexumcraft.platform.model.domain.ModelConfigurationDraft;
import com.nexumcraft.platform.model.domain.ModelServiceSource;
import com.nexumcraft.platform.model.domain.ModelType;
import com.nexumcraft.platform.model.repository.ModelConfigurationRepository;
import com.nexumcraft.platform.organization.domain.Permission;
import com.nexumcraft.platform.organization.domain.Role;
import com.nexumcraft.platform.organization.domain.RolePermission;
import com.nexumcraft.platform.organization.domain.UserRole;
import com.nexumcraft.platform.organization.repository.PermissionRepository;
import com.nexumcraft.platform.organization.repository.RolePermissionRepository;
import com.nexumcraft.platform.organization.repository.RoleRepository;
import com.nexumcraft.platform.organization.repository.UserRoleRepository;
import com.nexumcraft.platform.organization.security.MenuPermissionCatalog;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.project.repository.ProjectRepositoryConfigurationRepository;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceTask;
import com.nexumcraft.platform.workspace.domain.WorkspaceTaskStatus;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceSnapshotRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceTaskRepository;
import java.util.List;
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

/** 验证工作台聚合接口只读取当前平台的真实持久化数据。 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DashboardControllerTest {
    private static final String PLATFORM_ID = "test-platform";
    private static final String PASSWORD = "correct-password";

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
    private WorkspaceRepository workspaceRepository;

    @Autowired
    private WorkspaceTaskRepository taskRepository;

    @Autowired
    private WorkspaceSnapshotRepository snapshotRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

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

    @BeforeEach
    void prepareData() {
        org.mockito.Mockito.when(captchaCodeGenerator.generate()).thenReturn("ABCD");
        sessionRepository.deleteAll();
        auditLogRepository.deleteAll();
        snapshotRepository.deleteAll();
        taskRepository.deleteAll();
        workspaceRepository.deleteAll();
        projectRepositoryConfigurationRepository.deleteAll();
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
        Role role = roleRepository.saveAndFlush(new Role(
                PLATFORM_ID, "dashboard-admin", "工作台管理员", "工作台测试角色", false));
        Permission permission = permissionRepository.saveAndFlush(new Permission(
                PLATFORM_ID, "platform:user:manage", "平台管理", "工作台测试权限"));
        Permission menuPermission = permissionRepository.saveAndFlush(new Permission(
                PLATFORM_ID, MenuPermissionCatalog.DASHBOARD, "工作台", "工作台菜单"));
        userRoleRepository.saveAndFlush(new UserRole(PLATFORM_ID, admin.getId(), role.getId()));
        rolePermissionRepository.saveAndFlush(
                new RolePermission(PLATFORM_ID, role.getId(), permission.getId()));
        rolePermissionRepository.saveAndFlush(
                new RolePermission(PLATFORM_ID, role.getId(), menuPermission.getId()));
    }

    @Test
    void shouldReturnEmptyDashboardForPlatformWithoutData() throws Exception {
        String token = login("admin");
        // 登录本身会记录登录日志，清理它以保持本测试只验证业务数据为空。
        auditLogRepository.deleteAll();

        mockMvc.perform(get("/api/v1/dashboard/stats")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectCount").value(0))
                .andExpect(jsonPath("$.data.workspaceCount").value(0))
                .andExpect(jsonPath("$.data.activeTaskCount").value(0));

        mockMvc.perform(get("/api/v1/dashboard/projects")
                        .param("page", "1")
                        .param("pageSize", "3")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isEmpty())
                .andExpect(jsonPath("$.data.total").value(0))
                .andExpect(jsonPath("$.data.totalPages").value(0));

        mockMvc.perform(get("/api/v1/dashboard/activities")
                        .param("page", "1")
                        .param("pageSize", "3")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isEmpty())
                .andExpect(jsonPath("$.data.total").value(0));
    }

    @Test
    void shouldAggregateProjectsWorkspacesTasksAndActivities() throws Exception {
        String token = login("admin");
        ProjectConfiguration project = saveProject("工作台真实项目");
        WorkspaceConfiguration workspace = workspaceRepository.saveAndFlush(new WorkspaceConfiguration(
                PLATFORM_ID, project.getId(), "主线工作区", ProjectType.BLANK, "main",
                "/tmp/nexum-dashboard-workspace", List.of("主线")));
        WorkspaceTask task = taskRepository.saveAndFlush(new WorkspaceTask(
                PLATFORM_ID, workspace.getId(), "agent-1", "需求分析"));
        auditLogRepository.saveAndFlush(new AuditLog(
                PLATFORM_ID, userRepository.findByPlatformIdAndUsername(PLATFORM_ID, "admin")
                        .orElseThrow().getId(), "WORKSPACE_SNAPSHOT_CREATED", "workspace",
                workspace.getId().toString(), "SUCCESS", "trace-dashboard", "快照已创建"));

        mockMvc.perform(get("/api/v1/dashboard/stats")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.projectCount").value(1))
                .andExpect(jsonPath("$.data.workspaceCount").value(1))
                .andExpect(jsonPath("$.data.activeTaskCount").value(1));

        mockMvc.perform(get("/api/v1/dashboard/projects")
                        .param("page", "1")
                        .param("pageSize", "3")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].id").value(project.getId().toString()))
                .andExpect(jsonPath("$.data.items[0].name").value("工作台真实项目"))
                .andExpect(jsonPath("$.data.items[0].type").value("blank"))
                .andExpect(jsonPath("$.data.items[0].workspaceCount").value(1))
                .andExpect(jsonPath("$.data.items[0].accent").isNotEmpty());

        mockMvc.perform(get("/api/v1/dashboard/activities")
                        .param("page", "1")
                        .param("pageSize", "3")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].title").value("工作区快照已创建"))
                .andExpect(jsonPath("$.data.items[0].detail").value(containsString(workspace.getId().toString())))
                .andExpect(jsonPath("$.data.items[0].tone").value("accent"));

        WorkspaceTask savedTask = taskRepository.findById(task.getId()).orElseThrow();
        savedTask.cancel();
        taskRepository.saveAndFlush(savedTask);
        mockMvc.perform(get("/api/v1/dashboard/stats")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.activeTaskCount").value(0));
    }

    @Test
    void shouldReturnDatabasePageMetadataForProjects() throws Exception {
        String token = login("admin");
        saveProject("工作台分页项目一");
        saveProject("工作台分页项目二");

        mockMvc.perform(get("/api/v1/dashboard/projects")
                        .param("page", "2")
                        .param("pageSize", "1")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(2))
                .andExpect(jsonPath("$.data.pageSize").value(1))
                .andExpect(jsonPath("$.data.items").isArray())
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.totalPages").value(2));
    }

    @Test
    void shouldRejectInvalidPagination() throws Exception {
        String token = login("admin");

        mockMvc.perform(get("/api/v1/dashboard/projects")
                        .param("page", "0")
                        .param("pageSize", "101")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    private ProjectConfiguration saveProject(String name) {
        ModelConfiguration text = modelRepository.saveAndFlush(new ModelConfiguration(
                PLATFORM_ID, new ModelConfigurationDraft(
                        "text-" + name, ModelServiceSource.COMPANY_GATEWAY, "text-" + name,
                        ModelType.TEXT_GENERATION, 65536, List.of(ModelCapability.TEXT_INPUT),
                        "文本模型", true, "http://localhost:9000/v1", ""), "[]", null));
        ModelConfiguration multimodal = modelRepository.saveAndFlush(new ModelConfiguration(
                PLATFORM_ID, new ModelConfigurationDraft(
                        "vision-" + name, ModelServiceSource.COMPANY_GATEWAY, "vision-" + name,
                        ModelType.MULTIMODAL, 65536, List.of(ModelCapability.IMAGE_INPUT),
                        "多模态模型", true, "http://localhost:9000/v1", ""), "[]", null));
        return projectRepository.saveAndFlush(new ProjectConfiguration(
                PLATFORM_ID, userRepository.findByPlatformIdAndUsername(PLATFORM_ID, "admin")
                        .orElseThrow().getId(), name, "工作台测试项目", ProjectType.BLANK, "空白目录",
                text.getId(), multimodal.getId()));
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
