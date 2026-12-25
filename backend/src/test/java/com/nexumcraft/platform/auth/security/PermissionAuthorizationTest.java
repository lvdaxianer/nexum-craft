package com.nexumcraft.platform.auth.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.PasswordEncryptionTestSupport;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.auth.repository.UserSessionRepository;
import com.nexumcraft.platform.auth.service.CaptchaCodeGenerator;
import com.nexumcraft.platform.auth.service.PasswordEncryptionService;
import com.nexumcraft.platform.organization.domain.Permission;
import com.nexumcraft.platform.organization.domain.Role;
import com.nexumcraft.platform.organization.domain.RolePermission;
import com.nexumcraft.platform.organization.domain.UserRole;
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
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.when;

/**
 * 验证安全链按平台权限编码做出授权决策。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(PermissionAuthorizationTest.ProbeController.class)
class PermissionAuthorizationTest {
    private static final String PLATFORM_ID = "test-platform";
    private static final String PASSWORD = "correct-password";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PlatformUserRepository userRepository;

    @Autowired
    private UserSessionRepository sessionRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private UserRoleRepository userRoleRepository;

    @Autowired
    private RolePermissionRepository rolePermissionRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PasswordEncryptionService passwordEncryptionService;

    @MockBean
    private CaptchaCodeGenerator captchaCodeGenerator;

    /**
     * 创建一个具备用户管理权限的测试主体。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @BeforeEach
    void prepareAuthorizedUser() {
        when(captchaCodeGenerator.generate()).thenReturn("ABCD");
        sessionRepository.deleteAll();
        rolePermissionRepository.deleteAll();
        userRoleRepository.deleteAll();
        userRepository.deleteAll();
        permissionRepository.deleteAll();
        roleRepository.deleteAll();
        PlatformUser user = userRepository.saveAndFlush(new PlatformUser(
                PLATFORM_ID, "operator", passwordEncoder.encode(PASSWORD), "用户管理员", null,
                UserStatus.ENABLED));
        Role role = roleRepository.saveAndFlush(new Role(
                PLATFORM_ID, "operator", "用户管理员", "测试角色", false));
        Permission permission = permissionRepository.saveAndFlush(new Permission(
                PLATFORM_ID, "platform:user:manage", "用户管理", "测试权限"));
        Permission menuPermission = permissionRepository.saveAndFlush(new Permission(
                PLATFORM_ID, MenuPermissionCatalog.USERS, "人员管理", "人员菜单"));
        userRoleRepository.saveAndFlush(new UserRole(PLATFORM_ID, user.getId(), role.getId()));
        rolePermissionRepository.saveAndFlush(
                new RolePermission(PLATFORM_ID, role.getId(), permission.getId()));
        rolePermissionRepository.saveAndFlush(
                new RolePermission(PLATFORM_ID, role.getId(), menuPermission.getId()));
        createUserWithPermission("menu-only", "仅菜单用户", "menu-only", menuPermission);
        createUserWithPermission("operation-only", "仅操作用户", "operation-only", permission);
        userRepository.saveAndFlush(new PlatformUser(
                PLATFORM_ID, "member", passwordEncoder.encode(PASSWORD), "普通成员", null,
                UserStatus.ENABLED));
        PlatformUser superAdmin = userRepository.saveAndFlush(new PlatformUser(
                PLATFORM_ID, "super-admin", passwordEncoder.encode(PASSWORD), "超级管理员", null,
                UserStatus.ENABLED));
        Role superAdminRole = roleRepository.saveAndFlush(new Role(
                PLATFORM_ID, "platform-admin", "平台管理员", "内置超级管理员角色", true));
        userRoleRepository.saveAndFlush(new UserRole(
                PLATFORM_ID, superAdmin.getId(), superAdminRole.getId()));
    }

    /**
     * 验证具有权限的用户可以访问管理员探针。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldAllowUserWithPermission() throws Exception {
        String token = login("operator");

        mockMvc.perform(get("/api/v1/admin/security-probe")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    /**
     * 验证内置平台管理员不依赖逐项权限记录即可访问已登记接口。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @Test
    void shouldAllowSuperAdminWithoutExplicitPermissions() throws Exception {
        String token = login("super-admin");

        mockMvc.perform(get("/api/v1/admin/security-probe")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    /**
     * 验证普通已认证用户可以读取非敏感的平台根目录健康状态。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-18
     */
    @Test
    void shouldAllowAuthenticatedUserToReadPlatformRootStatus() throws Exception {
        String token = login("member");

        mockMvc.perform(get("/api/v1/platform/root-status")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.configured").exists())
                .andExpect(jsonPath("$.data.usable").exists())
                .andExpect(jsonPath("$.data.rootDirectory").doesNotExist());
    }

    /**
     * 验证没有菜单权限的普通用户可以管理自己的 Git 凭据入口。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-25
     */
    @Test
    void shouldAllowAuthenticatedUserToReadOwnGitCredentials() throws Exception {
        String token = login("member");

        mockMvc.perform(get("/api/v1/account/git-credentials")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray());
    }

    /**
     * 验证普通用户不能读取平台设置内容。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-18
     */
    @Test
    void shouldRejectOrdinaryUserFromReadingPlatformSettings() throws Exception {
        String token = login("member");

        mockMvc.perform(get("/api/v1/platform/settings")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    /**
     * 验证根目录健康状态仍然要求登录身份。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-18
     */
    @Test
    void shouldRequireAuthenticationForPlatformRootStatus() throws Exception {
        mockMvc.perform(get("/api/v1/platform/root-status"))
                .andExpect(status().isUnauthorized());
    }

    /**
     * 验证已认证但没有管理权限的用户会被拒绝。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldRejectUserWithoutPermission() throws Exception {
        String token = login("member");

        mockMvc.perform(get("/api/v1/admin/security-probe")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    /**
     * 验证只有菜单权限而没有操作权限的用户会被拒绝。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @Test
    void shouldRejectUserWithMenuButWithoutOperationPermission() throws Exception {
        String token = login("menu-only");

        mockMvc.perform(get("/api/v1/admin/security-probe")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    /**
     * 验证只有操作权限而没有菜单权限的用户会被拒绝。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @Test
    void shouldRejectUserWithOperationButWithoutMenuPermission() throws Exception {
        String token = login("operation-only");

        mockMvc.perform(get("/api/v1/admin/security-probe")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    /**
     * 验证已认证用户访问未知受保护接口时默认拒绝。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @Test
    void shouldRejectUnknownProtectedApi() throws Exception {
        String token = login("operator");

        mockMvc.perform(get("/api/v1/not-registered")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    /**
     * 验证超级管理员访问未登记 API 时仍遵守 fail-closed 边界。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @Test
    void shouldRejectUnknownProtectedApiForSuperAdmin() throws Exception {
        String token = login("super-admin");

        mockMvc.perform(get("/api/v1/not-registered")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    /**
     * 创建仅绑定一个权限编码的测试用户。
     *
     * @param username 用户名
     * @param displayName 显示名称
     * @param roleCode 角色编码
     * @param permission 角色权限
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    private void createUserWithPermission(
            String username, String displayName, String roleCode, Permission permission) {
        PlatformUser user = userRepository.saveAndFlush(new PlatformUser(
                PLATFORM_ID, username, passwordEncoder.encode(PASSWORD), displayName, null,
                UserStatus.ENABLED));
        Role role = roleRepository.saveAndFlush(new Role(
                PLATFORM_ID, roleCode, displayName, "组合授权测试角色", false));
        userRoleRepository.saveAndFlush(new UserRole(PLATFORM_ID, user.getId(), role.getId()));
        rolePermissionRepository.saveAndFlush(
                new RolePermission(PLATFORM_ID, role.getId(), permission.getId()));
    }

    /**
     * 登录并返回访问凭证。
     *
     * @return 访问凭证
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private String login(String username) throws Exception {
        String captchaBody = mockMvc.perform(get("/api/v1/auth/captcha"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String captchaId = new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(captchaBody).path("data").path("captchaId").asText();
        String body = mockMvc.perform(
                        org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                                "/api/v1/auth/login")
                                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                                .content(PasswordEncryptionTestSupport.loginJson(
                                        passwordEncryptionService.publicKey(), username, PASSWORD, captchaId)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(body).path("data").path("accessToken").asText();
    }

    /**
     * 为测试提供管理员路径探针。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    /**
     * 为测试提供管理员路径探针。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @RestController
    static class ProbeController {
        /**
         * 提供需要用户管理权限的探针路由。
         *
         * @return 成功文本
         * @author lvdaxianer@yeah.net
         * @date 2026-12-02
         */
        @GetMapping("/api/v1/admin/security-probe")
        public String probe() {
            return "ok";
        }
    }
}
