package com.nexumcraft.platform.organization.web;

import static org.assertj.core.api.Assertions.assertThat;
import java.util.List;
import java.util.UUID;
import java.util.Set;
import java.util.stream.StreamSupport;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.hasItem;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.auth.PasswordEncryptionTestSupport;
import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.auth.repository.UserSessionRepository;
import com.nexumcraft.platform.auth.service.CaptchaCodeGenerator;
import com.nexumcraft.platform.auth.service.PasswordEncryptionService;
import com.nexumcraft.platform.organization.domain.Department;
import com.nexumcraft.platform.organization.domain.Permission;
import com.nexumcraft.platform.organization.domain.Role;
import com.nexumcraft.platform.organization.domain.RolePermission;
import com.nexumcraft.platform.organization.domain.UserRole;
import com.nexumcraft.platform.organization.repository.DepartmentRepository;
import com.nexumcraft.platform.organization.repository.PermissionRepository;
import com.nexumcraft.platform.organization.repository.RolePermissionRepository;
import com.nexumcraft.platform.organization.repository.RoleRepository;
import com.nexumcraft.platform.organization.repository.UserRoleRepository;
import com.nexumcraft.platform.organization.security.MenuPermissionCatalog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.when;

/**
 * 验证组织查询接口的平台隔离、部门树和分页契约。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrganizationQueryEndpointTest {
    private static final String PLATFORM_ID = "test-platform";
    private static final String OTHER_PLATFORM_ID = "other-platform";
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
    private DepartmentRepository departmentRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private UserRoleRepository userRoleRepository;

    @Autowired
    private RolePermissionRepository rolePermissionRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockBean
    private CaptchaCodeGenerator captchaCodeGenerator;

    private UUID rootDepartmentId;
    private UUID foreignDepartmentId;
    private UUID manageUsersPermissionId;

    /**
     * 准备两个平台的部门、用户、角色和权限数据。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @BeforeEach
    void prepareOrganizationData() {
        when(captchaCodeGenerator.generate()).thenReturn("ABCD");
        sessionRepository.deleteAll();
        rolePermissionRepository.deleteAll();
        userRoleRepository.deleteAll();
        userRepository.deleteAll();
        permissionRepository.deleteAll();
        roleRepository.deleteAll();
        jdbcTemplate.update("update departments set parent_id = null");
        departmentRepository.deleteAll();

        Department root = departmentRepository.saveAndFlush(
                new Department(PLATFORM_ID, null, "研发中心", 1));
        Department child = departmentRepository.saveAndFlush(
                new Department(PLATFORM_ID, root.getId(), "后端组", 1));
        foreignDepartmentId = departmentRepository.saveAndFlush(
                new Department(OTHER_PLATFORM_ID, null, "其他平台", 1)).getId();
        rootDepartmentId = root.getId();
        createUsers(child.getId(), foreignDepartmentId);
        createRolesAndPermissions();
    }

    /**
     * 验证部门树只返回当前平台并保留子部门关系。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldReturnPlatformScopedDepartmentTree() throws Exception {
        String token = login("alice");

        mockMvc.perform(get("/api/v1/organization/departments")
                        .param("page", "1")
                        .param("pageSize", "10")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(2))
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.items[0].name").value("研发中心"))
                .andExpect(jsonPath("$.data.items[0].children.length()").value(1));
    }

    /**
     * 验证按根部门查询用户时包含后代部门且分页字段稳定。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldPageUsersWithinDepartmentDescendants() throws Exception {
        String token = login("alice");

        mockMvc.perform(get("/api/v1/organization/users")
                        .param("departmentId", rootDepartmentId.toString())
                        .param("page", "1")
                        .param("pageSize", "1")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.pageSize").value(1))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.totalPages").value(1))
                .andExpect(jsonPath("$.data.items[0].username").value("alice"));

        mockMvc.perform(get("/api/v1/organization/users")
                        .param("page", "1")
                        .param("pageSize", "20")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[1].username").value("operator"))
                .andExpect(jsonPath("$.data.items[1].departmentName").value(""));
    }

    /**
     * 验证角色和权限目录均按当前平台隔离。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldReturnPlatformScopedRolesAndPermissions() throws Exception {
        String token = login("operator");

        mockMvc.perform(get("/api/v1/organization/roles")
                        .param("page", "1")
                        .param("pageSize", "10")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.items[0].code").value("operator"));

        String permissionsResponse = mockMvc.perform(get("/api/v1/organization/permissions")
                        .param("page", "1")
                        .param("pageSize", "10")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(5))
                .andReturn().getResponse().getContentAsString();
        var permissionItems = StreamSupport.stream(
                        objectMapper.readTree(permissionsResponse).path("data").path("items").spliterator(),
                        false)
                .toList();
        assertThat(permissionItems).anySatisfy(item -> {
            assertThat(item.path("code").asText()).isEqualTo("platform:user:manage");
            assertThat(item.path("type").asText()).isEqualTo("ACTION");
        });
        assertThat(permissionItems).anySatisfy(item -> {
            assertThat(item.path("code").asText()).isEqualTo("menu:projects");
            assertThat(item.path("type").asText()).isEqualTo("MENU");
            assertThat(item.path("route").asText()).isEqualTo("/projects");
            assertThat(item.path("groupCode").asText()).isEqualTo("platform");
        });
    }

    /**
     * 验证角色权限读取只返回当前平台已绑定的权限主键。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @Test
    void shouldReturnRolePermissionIds() throws Exception {
        String token = login("operator");
        UUID roleId = roleRepository.findByPlatformIdAndCode(PLATFORM_ID, "operator")
                .orElseThrow().getId();

        mockMvc.perform(get("/api/v1/organization/roles/{roleId}/permissions", roleId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roleId").value(roleId.toString()))
                .andExpect(jsonPath("$.data.permissionIds.length()").value(5))
                .andExpect(jsonPath("$.data.permissionIds", hasItem(
                        manageUsersPermissionId.toString())));
    }

    /**
     * 验证当前用户摘要返回角色继承的权限编码。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @Test
    void shouldReturnPermissionCodesInCurrentUserSummary() throws Exception {
        String token = login("operator");

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roleCodes", hasItem("operator")))
                .andExpect(jsonPath("$.data.permissionCodes").isArray())
                .andExpect(jsonPath("$.data.permissionCodes", hasItem(
                        "platform:user:manage")));
    }

    /**
     * 验证普通用户不能读取角色和权限目录。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldRejectDirectoryWithoutPermission() throws Exception {
        String token = login("member");

        mockMvc.perform(get("/api/v1/organization/permissions")
                        .param("page", "1")
                        .param("pageSize", "10")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));

        UUID roleId = roleRepository.findByPlatformIdAndCode(PLATFORM_ID, "operator")
                .orElseThrow().getId();
        mockMvc.perform(get("/api/v1/organization/roles/{roleId}/permissions", roleId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
    }

    /**
     * 验证超出总页数时返回稳定的空列表而不是空响应。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldReturnEmptyPageBeyondTotal() throws Exception {
        String token = login("operator");

        mockMvc.perform(get("/api/v1/organization/roles")
                        .param("page", "2")
                        .param("pageSize", "10")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.totalPages").value(1))
                .andExpect(jsonPath("$.data.items.length()").value(0));
    }

    /**
     * 验证非法分页参数返回字段校验错误。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldRejectInvalidPagination() throws Exception {
        String token = login("operator");

        mockMvc.perform(get("/api/v1/organization/roles")
                        .param("page", "0")
                        .param("pageSize", "101")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    /**
     * 验证跨平台部门标识不会泄露目标平台资源。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldRejectCrossPlatformDepartmentQuery() throws Exception {
        String token = login("alice");

        mockMvc.perform(get("/api/v1/organization/users")
                        .param("departmentId", foreignDepartmentId.toString())
                        .param("page", "1")
                        .param("pageSize", "20")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("NOT_FOUND"));
    }

    /**
     * 创建两个平台的测试用户。
     *
     * @param departmentId 当前平台用户部门
     * @param otherDepartmentId 其他平台用户部门
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private void createUsers(UUID departmentId, UUID otherDepartmentId) {
        userRepository.saveAndFlush(new PlatformUser(
                PLATFORM_ID, "alice", passwordEncoder.encode(PASSWORD), "Alice", departmentId,
                UserStatus.ENABLED));
        userRepository.saveAndFlush(new PlatformUser(
                PLATFORM_ID, "operator", passwordEncoder.encode(PASSWORD), "Operator", null,
                UserStatus.ENABLED));
        userRepository.saveAndFlush(new PlatformUser(
                PLATFORM_ID, "member", passwordEncoder.encode(PASSWORD), "Member", null,
                UserStatus.ENABLED));
        userRepository.saveAndFlush(new PlatformUser(
                OTHER_PLATFORM_ID, "bob", passwordEncoder.encode(PASSWORD), "Bob",
                otherDepartmentId, UserStatus.ENABLED));
    }

    /**
     * 创建两个平台的角色和权限目录。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private void createRolesAndPermissions() {
        Role operator = roleRepository.saveAndFlush(new Role(
                PLATFORM_ID, "operator", "组织管理员",
                "组织目录管理权限", false));
        Permission manageUsers = permissionRepository.saveAndFlush(new Permission(
                PLATFORM_ID, "platform:user:manage", "用户管理", "组织目录管理权限"));
        manageUsersPermissionId = manageUsers.getId();
        List<Permission> menuPermissions = MenuPermissionCatalog.definitions().stream()
                .filter(definition -> Set.of(
                        MenuPermissionCatalog.DEPARTMENTS,
                        MenuPermissionCatalog.USERS,
                        MenuPermissionCatalog.ROLES).contains(definition.code()))
                .map(definition -> permissionRepository.saveAndFlush(new Permission(
                        PLATFORM_ID, definition.code(), definition.name(),
                        definition.groupName() + "菜单")))
                .toList();
        PlatformUser operatorUser = userRepository.findByPlatformIdAndUsername(
                PLATFORM_ID, "operator").orElseThrow();
        PlatformUser alice = userRepository.findByPlatformIdAndUsername(
                PLATFORM_ID, "alice").orElseThrow();
        Permission projectsMenu = permissionRepository.saveAndFlush(new Permission(
                PLATFORM_ID, MenuPermissionCatalog.PROJECTS, "项目", "项目菜单"));
        menuPermissions = new java.util.ArrayList<>(menuPermissions);
        menuPermissions.add(projectsMenu);
        rolePermissionRepository.saveAndFlush(new RolePermission(
                PLATFORM_ID, operator.getId(), manageUsers.getId()));
        for (Permission permission : menuPermissions) {
            rolePermissionRepository.saveAndFlush(new RolePermission(
                    PLATFORM_ID, operator.getId(), permission.getId()));
        }
        for (PlatformUser user : List.of(operatorUser, alice)) {
            userRoleRepository.saveAndFlush(new UserRole(
                    PLATFORM_ID, user.getId(), operator.getId()));
        }
        roleRepository.saveAndFlush(new Role(
                OTHER_PLATFORM_ID, "other-reader", "其他平台读取者",
                "其他平台权限", false));
        permissionRepository.saveAndFlush(new Permission(
                OTHER_PLATFORM_ID, "other:read", "其他平台读取", "其他平台权限"));
    }

    /**
     * 登录并返回访问令牌。
     *
     * @param username 登录名
     * @return Bearer 令牌
     * @throws Exception 登录请求失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private String login(String username) throws Exception {
        String captchaResponse = mockMvc.perform(get("/api/v1/auth/captcha"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String captchaId = objectMapper.readTree(captchaResponse).path("data").path("captchaId").asText();
        String body = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PasswordEncryptionTestSupport.loginJson(
                                passwordEncryptionService.publicKey(), username, PASSWORD, captchaId)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode response = objectMapper.readTree(body);
        return response.path("data").path("accessToken").asText();
    }

    /**
     * 构造 Bearer 认证头。
     *
     * @param token 访问令牌
     * @return Authorization 头值
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private String bearer(String token) {
        return "Bearer " + token;
    }
}
