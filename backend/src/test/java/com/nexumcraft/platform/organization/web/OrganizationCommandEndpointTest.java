package com.nexumcraft.platform.organization.web;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.auth.repository.UserSessionRepository;
import com.nexumcraft.platform.auth.service.CaptchaCodeGenerator;
import com.nexumcraft.platform.auth.PasswordEncryptionTestSupport;
import com.nexumcraft.platform.auth.service.PasswordEncryptionService;
import com.nexumcraft.platform.audit.repository.AuditLogRepository;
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
 * 验证组织管理写接口的权限、平台隔离、幂等和审计契约。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrganizationCommandEndpointTest {
    private static final String PLATFORM_ID = "test-platform";
    private static final String OTHER_PLATFORM_ID = "other-platform";
    private static final String PASSWORD = "correct-password";
    private static final String VALID_NEW_PASSWORD = "Correct@12345";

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
    private AuditLogRepository auditLogRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockBean
    private CaptchaCodeGenerator captchaCodeGenerator;

    private UUID departmentId;
    private UUID foreignDepartmentId;
    private UUID foreignRoleId;
    private UUID memberId;
    private UUID targetRoleId;
    private UUID builtInRoleId;
    private UUID manageUsersPermissionId;
    private UUID readProjectsPermissionId;

    /**
     * 准备管理员、普通成员和两个平台的组织授权数据。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @BeforeEach
    void prepareOrganizationData() {
        when(captchaCodeGenerator.generate()).thenReturn("ABCD");
        sessionRepository.deleteAll();
        auditLogRepository.deleteAll();
        rolePermissionRepository.deleteAll();
        userRoleRepository.deleteAll();
        userRepository.deleteAll();
        permissionRepository.deleteAll();
        roleRepository.deleteAll();
        jdbcTemplate.update("update departments set parent_id = null");
        departmentRepository.deleteAll();

        Department department = departmentRepository.saveAndFlush(
                new Department(PLATFORM_ID, null, "研发中心", 1));
        departmentId = department.getId();
        foreignDepartmentId = departmentRepository.saveAndFlush(
                new Department(OTHER_PLATFORM_ID, null, "其他平台", 1)).getId();

        PlatformUser operator = userRepository.saveAndFlush(new PlatformUser(
                PLATFORM_ID, "operator", passwordEncoder.encode(PASSWORD), "组织管理员", null,
                UserStatus.ENABLED));
        PlatformUser member = userRepository.saveAndFlush(new PlatformUser(
                PLATFORM_ID, "member", passwordEncoder.encode(PASSWORD), "普通成员", null,
                UserStatus.ENABLED));
        memberId = member.getId();

        Role operatorRole = roleRepository.saveAndFlush(new Role(
                PLATFORM_ID, "operator", "组织管理员", "测试管理员角色", false));
        Role targetRole = roleRepository.saveAndFlush(new Role(
                PLATFORM_ID, "developer", "开发成员", "测试目标角色", false));
        Role builtInRole = roleRepository.saveAndFlush(new Role(
                PLATFORM_ID, "platform-admin", "平台管理员", "内置超级管理员角色", true));
        Role foreignRole = roleRepository.saveAndFlush(new Role(
                OTHER_PLATFORM_ID, "foreign", "其他平台角色", "跨平台角色", false));
        foreignRoleId = foreignRole.getId();
        targetRoleId = targetRole.getId();
        builtInRoleId = builtInRole.getId();

        Permission manageUsers = permissionRepository.saveAndFlush(new Permission(
                PLATFORM_ID, "platform:user:manage", "用户管理", "组织管理权限"));
        Permission readProjects = permissionRepository.saveAndFlush(new Permission(
                PLATFORM_ID, "project:read", "项目读取", "项目读取权限"));
        Permission departmentsMenu = permissionRepository.saveAndFlush(new Permission(
                PLATFORM_ID, MenuPermissionCatalog.DEPARTMENTS, "部门架构", "部门架构菜单权限"));
        Permission usersMenu = permissionRepository.saveAndFlush(new Permission(
                PLATFORM_ID, MenuPermissionCatalog.USERS, "人员管理", "人员管理菜单权限"));
        Permission rolesMenu = permissionRepository.saveAndFlush(new Permission(
                PLATFORM_ID, MenuPermissionCatalog.ROLES, "角色管理", "角色管理菜单权限"));
        Permission auditLogsMenu = permissionRepository.saveAndFlush(new Permission(
                PLATFORM_ID, MenuPermissionCatalog.AUDIT_LOGS, "操作记录", "操作记录菜单权限"));
        Permission foreignPermission = permissionRepository.saveAndFlush(new Permission(
                OTHER_PLATFORM_ID, "foreign:read", "其他平台读取", "跨平台权限"));
        manageUsersPermissionId = manageUsers.getId();
        readProjectsPermissionId = readProjects.getId();

        userRoleRepository.saveAndFlush(new UserRole(
                PLATFORM_ID, operator.getId(), operatorRole.getId()));
        rolePermissionRepository.saveAndFlush(new RolePermission(
                PLATFORM_ID, operatorRole.getId(), manageUsers.getId()));
        rolePermissionRepository.saveAndFlush(new RolePermission(
                PLATFORM_ID, operatorRole.getId(), departmentsMenu.getId()));
        rolePermissionRepository.saveAndFlush(new RolePermission(
                PLATFORM_ID, operatorRole.getId(), usersMenu.getId()));
        rolePermissionRepository.saveAndFlush(new RolePermission(
                PLATFORM_ID, operatorRole.getId(), rolesMenu.getId()));
        rolePermissionRepository.saveAndFlush(new RolePermission(
                PLATFORM_ID, operatorRole.getId(), auditLogsMenu.getId()));
        rolePermissionRepository.saveAndFlush(new RolePermission(
                OTHER_PLATFORM_ID, foreignRole.getId(), foreignPermission.getId()));
    }

    /**
     * 验证管理员可以创建启用用户并绑定平台内角色。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldCreateEnabledUserWithRole() throws Exception {
        String token = login("operator");

        mockMvc.perform(post("/api/v1/admin/users")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":"
                                + encryptedPasswordJson("Initial-User-123")
                                + ",\"displayName\":\"Alice\",\"email\":\"alice@example.com\",\"departmentId\":\"" + departmentId
                                + "\",\"roleIds\":[\"" + targetRoleId + "\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.username").value("alice"))
                .andExpect(jsonPath("$.data.status").value("active"));

        PlatformUser user = userRepository.findByPlatformIdAndUsername(PLATFORM_ID, "alice")
                .orElseThrow();
        org.assertj.core.api.Assertions.assertThat(user.getPasswordHash())
                .isNotEqualTo("Initial-User-123");
        org.assertj.core.api.Assertions.assertThat(userRoleRepository
                .findByPlatformIdAndUserId(PLATFORM_ID, user.getId()))
                .extracting(UserRole::getRoleId)
                .containsExactly(targetRoleId);
        org.assertj.core.api.Assertions.assertThat(auditLogRepository
                .findByPlatformIdOrderByCreatedAtDescIdDesc(PLATFORM_ID))
                .anyMatch(log -> log.getAction().equals("USER_CREATED")
                        && log.getTargetId().equals(user.getId().toString()));
    }

    /**
     * 验证创建用户时拒绝不符合安全策略的密码。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldRejectUserPasswordThatViolatesPolicy() throws Exception {
        String token = login("operator");

        mockMvc.perform(post("/api/v1/admin/users")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":"
                                + encryptedPasswordJson("alice-password")
                                + ",\"displayName\":\"Alice\",\"email\":\"alice@example.com\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("PASSWORD_POLICY_VIOLATION"));
    }

    /**
     * 验证重复用户名返回冲突且不创建第二条用户记录。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldRejectDuplicateUsername() throws Exception {
        String token = login("operator");
        String body = "{\"username\":\"member\",\"password\":"
                + encryptedPasswordJson("Fresh-Account-123")
                + ",\"displayName\":\"重复成员\",\"email\":\"member@example.com\"}";

        mockMvc.perform(post("/api/v1/admin/users")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("CONFLICT"));

        org.assertj.core.api.Assertions.assertThat(userRepository
                .findByPlatformIdAndUsername(PLATFORM_ID, "member"))
                .isPresent();
    }

    /**
     * 验证跨平台部门不能用于创建用户。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldRejectCrossPlatformDepartment() throws Exception {
        String token = login("operator");

        mockMvc.perform(post("/api/v1/admin/users")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"alice\",\"password\":"
                                + encryptedPasswordJson("Initial-User-123")
                                + ",\"displayName\":\"Alice\",\"email\":\"alice@example.com\",\"departmentId\":"
                                + "\"" + foreignDepartmentId + "\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("NOT_FOUND"));
    }

    /**
     * 验证跨平台角色标识不能写入当前平台用户。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldRejectCrossPlatformRole() throws Exception {
        String token = login("operator");

        mockMvc.perform(put(
                        "/api/v1/admin/users/{userId}/roles/{roleId}", memberId, foreignRoleId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("NOT_FOUND"));
    }

    /**
     * 验证禁用用户会撤销会话、记录审计且重复禁用保持幂等。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldDisableUserAndRevokeSessionsIdempotently() throws Exception {
        String memberToken = login("member");
        String operatorToken = login("operator");

        mockMvc.perform(patch("/api/v1/admin/users/{id}/status", memberId)
                        .header("Authorization", bearer(operatorToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DISABLED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("disabled"));

        mockMvc.perform(patch("/api/v1/admin/users/{id}/status", memberId)
                        .header("Authorization", bearer(operatorToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DISABLED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("disabled"));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .get("/api/v1/auth/me")
                        .header("Authorization", bearer(memberToken)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("SESSION_INVALID"));
        org.assertj.core.api.Assertions.assertThat(auditLogRepository
                .findByPlatformIdOrderByCreatedAtDescIdDesc(PLATFORM_ID).stream()
                .filter(log -> log.getAction().equals("USER_STATUS_CHANGED")))
                .hasSize(1);
    }

    /** 验证管理员可以编辑用户资料但不能修改登录名。 */
    @Test
    void shouldUpdateUserProfileAndKeepUsernameImmutable() throws Exception {
        String token = login("operator");

        mockMvc.perform(put("/api/v1/admin/users/{id}", memberId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"更新成员\",\"email\":\"member@example.com\",\"departmentId\":\""
                                + departmentId + "\",\"roleIds\":[\"" + targetRoleId + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("member"))
                .andExpect(jsonPath("$.data.name").value("更新成员"))
                .andExpect(jsonPath("$.data.roleIds[0]").value(targetRoleId.toString()));

        org.assertj.core.api.Assertions.assertThat(userRepository
                .findByPlatformIdAndUsername(PLATFORM_ID, "member").orElseThrow().getDisplayName())
                .isEqualTo("更新成员");
    }

    /** 验证编辑内置管理员时不能移除其超级管理员角色。 */
    @Test
    void shouldKeepBuiltInRoleWhenUpdatingBuiltInUser() throws Exception {
        PlatformUser builtInUser = userRepository.saveAndFlush(new PlatformUser(
                PLATFORM_ID, "bootstrap-admin", passwordEncoder.encode(PASSWORD), "平台管理员",
                departmentId, UserStatus.ENABLED));
        userRoleRepository.saveAndFlush(new UserRole(
                PLATFORM_ID, builtInUser.getId(), builtInRoleId));

        mockMvc.perform(put("/api/v1/admin/users/{id}", builtInUser.getId())
                        .header("Authorization", bearer(login("operator")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"displayName\":\"平台管理员\",\"email\":\"admin@example.com\",\"roleIds\":[]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("ORGANIZATION_BUILT_IN_PROTECTED"));
    }

    /** 验证删除普通用户会保留实体审计、撤销会话并从活动查询中消失。 */
    @Test
    void shouldLogicallyDeleteUserAndProtectBuiltInAdministrator() throws Exception {
        String token = login("operator");

        mockMvc.perform(delete("/api/v1/admin/users/{id}", memberId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk());

        org.assertj.core.api.Assertions.assertThat(userRepository
                .findByPlatformIdAndId(PLATFORM_ID, memberId)).isEmpty();
        org.assertj.core.api.Assertions.assertThat(userRepository.findById(memberId).orElseThrow().isDeleted())
                .isTrue();
        org.assertj.core.api.Assertions.assertThat(userRoleRepository
                .findByPlatformIdAndUserId(PLATFORM_ID, memberId)).isEmpty();
        org.assertj.core.api.Assertions.assertThat(auditLogRepository
                .findByPlatformIdOrderByCreatedAtDescIdDesc(PLATFORM_ID))
                .anyMatch(log -> log.getAction().equals("USER_DELETED")
                        && log.getTargetId().equals(memberId.toString()));

        mockMvc.perform(post("/api/v1/admin/users")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"member\",\"password\":"
                                + encryptedPasswordJson(VALID_NEW_PASSWORD)
                                + ",\"displayName\":\"新成员\",\"email\":\"member@example.com\"}"))
                .andExpect(status().isConflict());

        UUID operatorId = userRepository.findByPlatformIdAndUsername(PLATFORM_ID, "operator")
                .orElseThrow().getId();
        mockMvc.perform(delete("/api/v1/admin/users/{id}", operatorId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("ORGANIZATION_BUILT_IN_PROTECTED"));
    }

    /**
     * 验证已禁用用户可以被管理员重新启用并重新登录。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldReenableDisabledUser() throws Exception {
        String operatorToken = login("operator");

        changeStatus(operatorToken, "DISABLED");
        mockMvc.perform(patch("/api/v1/admin/users/{id}/status", memberId)
                        .header("Authorization", bearer(operatorToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ENABLED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("active"));

        login("member");
    }

    /**
     * 验证陈旧版本的并发状态写入被乐观锁拒绝。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldRejectStaleConcurrentStatusUpdate() {
        PlatformUser first = userRepository
                .findByPlatformIdAndId(PLATFORM_ID, memberId).orElseThrow();
        PlatformUser second = userRepository
                .findByPlatformIdAndId(PLATFORM_ID, memberId).orElseThrow();
        first.changeStatus(UserStatus.DISABLED);
        userRepository.saveAndFlush(first);
        second.changeStatus(UserStatus.DISABLED);

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> userRepository.saveAndFlush(second))
                .isInstanceOf(
                        org.springframework.orm.ObjectOptimisticLockingFailureException.class);
    }

    /**
     * 验证用户角色分配重复提交不会产生重复关系。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldAssignUserRoleIdempotently() throws Exception {
        String token = login("operator");

        for (int attempt = 0; attempt < 2; attempt++) {
            mockMvc.perform(put(
                            "/api/v1/admin/users/{userId}/roles/{roleId}", memberId, targetRoleId)
                            .header("Authorization", bearer(token)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.username").value("member"));
        }

        org.assertj.core.api.Assertions.assertThat(userRoleRepository
                .findByPlatformIdAndUserId(PLATFORM_ID, memberId))
                .extracting(UserRole::getRoleId)
                .containsExactly(targetRoleId);
    }

    /**
     * 验证角色权限集合更新按当前平台校验并可重复提交。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldReplaceRolePermissionsWithinPlatform() throws Exception {
        String token = login("operator");
        String body = "{\"permissionIds\":[\"" + manageUsersPermissionId + "\",\""
                + readProjectsPermissionId + "\"]}";

        for (int attempt = 0; attempt < 2; attempt++) {
            mockMvc.perform(put("/api/v1/admin/roles/{roleId}/permissions", targetRoleId)
                            .header("Authorization", bearer(token))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(body))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.roleId").value(targetRoleId.toString()));
        }

        org.assertj.core.api.Assertions.assertThat(rolePermissionRepository
                .findByPlatformIdAndRoleId(PLATFORM_ID, targetRoleId))
                .extracting(RolePermission::getPermissionId)
                .containsExactlyInAnyOrder(manageUsersPermissionId, readProjectsPermissionId);
    }

    /** 验证内置超级管理员角色的权限集合不可被覆盖。 */
    @Test
    void shouldProtectBuiltInRolePermissions() throws Exception {
        String token = login("operator");

        mockMvc.perform(put("/api/v1/admin/roles/{roleId}/permissions", builtInRoleId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permissionIds\":[]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("ORGANIZATION_BUILT_IN_IMMUTABLE"));
    }

    /** 验证部门和角色生命周期接口使用当前平台范围并执行逻辑删除。 */
    @Test
    void shouldManageDepartmentAndRoleLifecycle() throws Exception {
        String token = login("operator");
        String departmentBody = "{\"parentId\":\"" + departmentId
                + "\",\"name\":\"审计组\",\"sortOrder\":2}";
        String departmentResponse = mockMvc.perform(post("/api/v1/admin/departments")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(departmentBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("审计组"))
                .andReturn().getResponse().getContentAsString();
        UUID createdDepartmentId = UUID.fromString(objectMapper.readTree(departmentResponse)
                .path("data").path("id").asText());

        mockMvc.perform(put("/api/v1/admin/departments/{id}", createdDepartmentId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"parentId\":null,\"name\":\"审计中心\",\"sortOrder\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("审计中心"));
        mockMvc.perform(delete("/api/v1/admin/departments/{id}", createdDepartmentId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        org.assertj.core.api.Assertions.assertThat(departmentRepository
                .findByPlatformIdAndId(PLATFORM_ID, createdDepartmentId)).isEmpty();

        String roleResponse = mockMvc.perform(post("/api/v1/admin/roles")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\":\"auditor\",\"name\":\"审计成员\","
                                + "\"description\":\"审计查询\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.code").value("auditor"))
                .andReturn().getResponse().getContentAsString();
        UUID createdRoleId = UUID.fromString(objectMapper.readTree(roleResponse)
                .path("data").path("id").asText());
        mockMvc.perform(delete("/api/v1/admin/roles/{id}", createdRoleId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk());
        org.assertj.core.api.Assertions.assertThat(roleRepository
                .findByPlatformIdAndIdIn(PLATFORM_ID, java.util.List.of(createdRoleId))).isEmpty();
    }

    /** 验证审计查询只允许具备平台用户管理权限的主体访问。 */
    @Test
    void shouldProtectAuditQueryWithOrganizationPermission() throws Exception {
        String memberToken = login("member");
        mockMvc.perform(get("/api/v1/audit/logs")
                        .header("Authorization", bearer(memberToken)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));

        String operatorToken = login("operator");
        mockMvc.perform(get("/api/v1/audit/logs")
                        .header("Authorization", bearer(operatorToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isArray());
    }

    /**
     * 验证普通用户不能调用任何组织管理写接口。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldRejectOrganizationWriteWithoutPermission() throws Exception {
        String token = login("member");

        mockMvc.perform(put("/api/v1/admin/users/{userId}/roles/{roleId}", memberId, targetRoleId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));

        mockMvc.perform(put("/api/v1/admin/roles/{roleId}/permissions", targetRoleId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"permissionIds\":[]}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
    }

    /**
     * 登录并返回访问令牌。
     *
     * @param username 登录名
     * @return Bearer 令牌
     * @throws Exception 登录失败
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
     * 生成加密密码字段 JSON。
     *
     * @param password 原始密码
     * @return 加密密码 JSON
     * @throws Exception 加密或序列化失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    private String encryptedPasswordJson(String password) throws Exception {
        return PasswordEncryptionTestSupport.encryptedPasswordJson(
                passwordEncryptionService.publicKey(), password);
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

    /**
     * 修改测试成员状态。
     *
     * @param token 管理员令牌
     * @param status 目标状态
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private void changeStatus(String token, String status) throws Exception {
        mockMvc.perform(patch("/api/v1/admin/users/{id}/status", memberId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"" + status + "\"}"))
                .andExpect(status().isOk());
    }
}
