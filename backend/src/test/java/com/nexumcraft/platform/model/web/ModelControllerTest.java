package com.nexumcraft.platform.model.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.auth.PasswordEncryptionTestSupport;
import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.auth.repository.UserSessionRepository;
import com.nexumcraft.platform.auth.service.CaptchaCodeGenerator;
import com.nexumcraft.platform.auth.service.PasswordEncryptionService;
import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import com.nexumcraft.platform.model.repository.ModelConfigurationRepository;
import com.nexumcraft.platform.model.domain.ModelCapability;
import com.nexumcraft.platform.model.domain.ModelProbeStatus;
import com.nexumcraft.platform.model.domain.ModelType;
import com.nexumcraft.platform.model.service.ModelProbeResult;
import com.nexumcraft.platform.model.service.ModelProbeService;
import com.nexumcraft.platform.organization.domain.Permission;
import com.nexumcraft.platform.organization.domain.Role;
import com.nexumcraft.platform.organization.domain.RolePermission;
import com.nexumcraft.platform.organization.domain.UserRole;
import com.nexumcraft.platform.organization.repository.PermissionRepository;
import com.nexumcraft.platform.organization.repository.RolePermissionRepository;
import com.nexumcraft.platform.organization.repository.RoleRepository;
import com.nexumcraft.platform.organization.repository.UserRoleRepository;
import com.nexumcraft.platform.organization.security.MenuPermissionCatalog;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.project.repository.ProjectRepositoryConfigurationRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceSnapshotRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceTaskRepository;
import java.util.Map;
import java.util.List;
import java.util.UUID;
import java.time.Instant;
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
 * 验证模型管理 REST API 的认证、权限、筛选和生命周期契约。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ModelControllerTest {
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
    private WorkspaceTaskRepository workspaceTaskRepository;

    @Autowired
    private WorkspaceSnapshotRepository workspaceSnapshotRepository;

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

    @MockBean
    private ModelProbeService modelProbeService;

    /**
     * 准备具备模型管理权限的管理员和普通成员。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-03
     */
    @BeforeEach
    void prepareUsers() {
        when(captchaCodeGenerator.generate()).thenReturn("ABCD");
        when(modelProbeService.probe(anyString(), anyString(), any()))
                .thenReturn(new ModelProbeResult(
                        ModelProbeStatus.SUCCESS, 1L, true, ModelType.TEXT_GENERATION,
                        List.of(ModelCapability.TEXT_INPUT), Instant.now(), "模型连接正常"));
        sessionRepository.deleteAll();
        workspaceSnapshotRepository.deleteAll();
        workspaceTaskRepository.deleteAll();
        workspaceRepository.deleteAll();
        projectRepositoryConfigurationRepository.deleteAll();
        projectRepository.deleteAll();
        modelRepository.deleteAll();
        rolePermissionRepository.deleteAll();
        userRoleRepository.deleteAll();
        userRepository.deleteAll();
        permissionRepository.deleteAll();
        roleRepository.deleteAll();
        PlatformUser admin = saveUser("admin", "平台管理员");
        PlatformUser member = saveUser("member", "普通成员");
        Role role = roleRepository.saveAndFlush(new Role(
                PLATFORM_ID, "model-admin", "模型管理员", "模型管理测试角色", false));
        Permission permission = permissionRepository.saveAndFlush(new Permission(
                PLATFORM_ID, "platform:user:manage", "平台模型管理", "模型管理测试权限"));
        Permission menuPermission = permissionRepository.saveAndFlush(new Permission(
                PLATFORM_ID, MenuPermissionCatalog.MODELS, "模型广场", "模型菜单"));
        userRoleRepository.saveAndFlush(new UserRole(PLATFORM_ID, admin.getId(), role.getId()));
        rolePermissionRepository.saveAndFlush(
                new RolePermission(PLATFORM_ID, role.getId(), permission.getId()));
        rolePermissionRepository.saveAndFlush(
                new RolePermission(PLATFORM_ID, role.getId(), menuPermission.getId()));
        auditLogRepository.deleteAll();
    }

    /**
     * 验证模型列表和变更接口都要求登录。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-03
     */
    @Test
    void shouldRequireAuthenticationForModelApis() throws Exception {
        mockMvc.perform(get("/api/v1/models")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/models")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(modelBody("unauthenticated-model", false)))
                .andExpect(status().isUnauthorized());
    }

    /**
     * 验证管理员可以创建模型并按关键字、类型和状态查询。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-03
     */
    @Test
    void shouldCreateAndFilterModels() throws Exception {
        String token = login("admin");
        String keyword = "model-" + UUID.randomUUID();
        createModel(token, keyword, "text-generation", true);
        createModel(token, keyword + "-disabled", "multimodal", false);

        mockMvc.perform(get("/api/v1/models")
                        .param("keyword", keyword)
                        .param("type", "text-generation")
                        .param("enabled", "true")
                        .param("page", "1")
                        .param("pageSize", "20")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].model").value(keyword))
                .andExpect(jsonPath("$.data.items[0].maxOutputTokens").value(32768));
        org.assertj.core.api.Assertions.assertThat(auditLogRepository
                .findByPlatformIdOrderByCreatedAtDescIdDesc(PLATFORM_ID))
                .anyMatch(log -> "MODEL_CREATED".equals(log.getAction()));
    }

    /**
     * 验证同类型模型可以并存，且生命周期操作不受默认状态阻止。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-03
     */
    @Test
    void shouldAllowMultipleModelsOfSameTypeAndManageLifecycle() throws Exception {
        String token = login("admin");
        String firstModel = "first-" + UUID.randomUUID();
        String secondModel = "second-" + UUID.randomUUID();
        String first = createModel(token, firstModel, "text-generation", true);
        String second = createModel(token, secondModel, "text-generation", true);

        mockMvc.perform(get("/api/v1/models")
                        .param("type", "text-generation")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items[0].isDefault").doesNotExist())
                .andExpect(jsonPath("$.data.items[1].isDefault").doesNotExist());
        mockMvc.perform(post("/api/v1/models/{id}/enabled", second)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("enabled", false)))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(false));
        mockMvc.perform(delete("/api/v1/models/{id}", second)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/models/{id}", first)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
    }

    /**
     * 验证普通成员不能变更模型。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-03
     */
    @Test
    void shouldRejectMutationWithoutModelPermission() throws Exception {
        String token = login("member");

        mockMvc.perform(post("/api/v1/models")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(modelBody("forbidden-model", false))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
    }

    /**
     * 验证服务端拒绝非法上下文长度。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-03
     */
    @Test
    void shouldRejectInvalidModelInput() throws Exception {
        String token = login("admin");
        Map<String, Object> body = Map.of(
                "name", "invalid-model",
                "provider", "company-gateway",
                "model", "invalid-model",
                "type", "text-generation",
                "contextWindow", 0,
                "enabled", true);

        mockMvc.perform(post("/api/v1/models")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    /**
     * 验证服务端拒绝超过上下文长度的最大输出容量。
     *
     * @throws Exception MockMvc 执行失败
     */
    @Test
    void shouldRejectOutputCapacityAboveContextWindow() throws Exception {
        String token = login("admin");
        Map<String, Object> body = Map.of(
                "name", "invalid-output-capacity",
                "provider", "company-gateway",
                "model", "invalid-output-capacity",
                "type", "text-generation",
                "contextWindow", 65536,
                "maxOutputTokens", 65537,
                "accessUrl", "http://localhost:9000/v1",
                "enabled", true);

        mockMvc.perform(post("/api/v1/models")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    /**
     * 验证服务端拒绝未登记的服务来源和能力标签。
     *
     * @throws Exception MockMvc 执行失败
     */
    @Test
    void shouldRejectUnknownModelSourceAndCapability() throws Exception {
        String token = login("admin");
        Map<String, Object> body = Map.of(
                "name", "unknown-enum-model",
                "provider", "unknown-source",
                "model", "unknown-enum-model",
                "type", "text-generation",
                "contextWindow", 65536,
                "capabilities", List.of("unknown-capability"),
                "description", "测试非法枚举",
                "enabled", true);

        mockMvc.perform(post("/api/v1/models")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    /**
     * 验证服务端单独拒绝未登记的能力标签。
     *
     * @throws Exception MockMvc 执行失败
     */
    @Test
    void shouldRejectUnknownModelCapability() throws Exception {
        String token = login("admin");
        Map<String, Object> body = Map.of(
                "name", "unknown-capability-model",
                "provider", "company-gateway",
                "model", "unknown-capability-model",
                "type", "text-generation",
                "contextWindow", 65536,
                "capabilities", List.of("not-registered"),
                "description", "测试非法能力标签",
                "enabled", true);

        mockMvc.perform(post("/api/v1/models")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    /**
     * 验证探测失败时不保存模型，并返回探测状态和耗时。
     *
     * @throws Exception MockMvc 执行失败
     */
    @Test
    void shouldNotPersistModelWhenProbeFails() throws Exception {
        String token = login("admin");
        String model = "probe-failed-" + UUID.randomUUID();
        when(modelProbeService.probe(anyString(), anyString(), any()))
                .thenReturn(new ModelProbeResult(
                        ModelProbeStatus.UNREACHABLE, 12L, false, null, List.of(), Instant.now(),
                        "服务地址不可达"));

        mockMvc.perform(post("/api/v1/models")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(modelBody(model, true))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("MODEL_PROBE_FAILED"))
                .andExpect(jsonPath("$.message").value("模型探测失败"))
                .andExpect(jsonPath("$.details.probeStatus").value("unreachable"))
                .andExpect(jsonPath("$.details.probeLatencyMs").value(12))
                .andExpect(jsonPath("$.details.probeMessage").value("服务地址不可达"));

        mockMvc.perform(get("/api/v1/models")
                        .param("keyword", model)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(0));
    }

    /**
     * 保存测试用户。
     *
     * @param username 登录名
     * @param displayName 展示名称
     * @return 已保存用户
     * @author lvdaxianer@yeah.net
     * @date 2026-12-03
     */
    private PlatformUser saveUser(String username, String displayName) {
        return userRepository.saveAndFlush(new PlatformUser(
                PLATFORM_ID, username, passwordEncoder.encode(PASSWORD), displayName,
                null, UserStatus.ENABLED));
    }

    /**
     * 创建模型并返回模型 ID。
     *
     * @param token 访问令牌
     * @param model 模型标识
     * @param type 模型类型
     * @param enabled 是否启用
     * @return 模型 ID
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-03
     */
    private String createModel(String token, String model, String type, boolean enabled) throws Exception {
        String body = modelBody(model, enabled).replace("text-generation", type);
        String response = mockMvc.perform(post("/api/v1/models")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).path("data").path("id").asText();
    }

    /**
     * 登录并返回访问令牌。
     *
     * @param username 登录名
     * @return 访问令牌
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-03
     */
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

    /**
     * 构造模型 JSON。
     *
     * @param model 模型标识
     * @param enabled 是否启用
     * @return 模型 JSON
     * @author lvdaxianer@yeah.net
     * @date 2026-12-03
     */
    private String modelBody(String model, boolean enabled) {
        return "{\"name\":\"" + model
                + "\",\"provider\":\"company-gateway\",\"model\":\"" + model
                + "\",\"type\":\"text-generation\","
                + "\"contextWindow\":65536,\"maxOutputTokens\":32768,"
                + "\"capabilities\":[\"code-generation\"],"
                + "\"description\":\"测试模型\",\"enabled\":" + enabled
                + ",\"accessUrl\":\"http://localhost:9000/v1\",\"apiKey\":\"test-api-key\"}";
    }

    /**
     * 构造 Bearer 认证头。
     *
     * @param token 访问令牌
     * @return Bearer 头值
     * @author lvdaxianer@yeah.net
     * @date 2026-12-03
     */
    private String bearer(String token) {
        return "Bearer " + token;
    }
}
