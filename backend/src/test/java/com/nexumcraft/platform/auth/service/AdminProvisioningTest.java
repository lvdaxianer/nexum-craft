package com.nexumcraft.platform.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;

import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.organization.security.MenuPermissionCatalog;
import com.nexumcraft.platform.organization.repository.PermissionRepository;
import com.nexumcraft.platform.organization.repository.RolePermissionRepository;
import com.nexumcraft.platform.organization.repository.UserRoleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

/**
 * 验证平台启动时可以按显式配置预置首个管理员账号。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
    "nexum.auth.admin.username=bootstrap-admin",
    "nexum.auth.admin.password=Bootstrap-Init-123",
    "nexum.auth.admin.display-name=初始管理员",
    "nexum.auth.admin.sync-password=true"
})
class AdminProvisioningTest {
    @Autowired
    private PlatformUserRepository userRepository;

    @Autowired
    private UserRoleRepository userRoleRepository;

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private RolePermissionRepository rolePermissionRepository;

    @Autowired
    private AdminProvisioningService provisioningService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * 验证管理员账号以密码摘要形式预置且可按平台范围查询。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldProvisionConfiguredAdminWithoutPlainPassword() {
        assertThat(userRepository.findByPlatformIdAndUsername("test-platform", "bootstrap-admin"))
                .get()
                .satisfies(user -> {
                    assertThat(user.getDisplayName()).isEqualTo("初始管理员");
                    assertThat(user.getPasswordHash()).isNotEqualTo("Bootstrap-Init-123");
                    assertThat(userRoleRepository.findByPlatformIdAndUserId(
                            "test-platform", user.getId())).singleElement().satisfies(userRole -> {
                                assertThat(rolePermissionRepository.findByPlatformIdAndRoleId(
                                        "test-platform", userRole.getRoleId()).stream()
                                        .map(item -> permissionRepository.findById(
                                                item.getPermissionId()).orElseThrow().getCode())
                                        .toList())
                                        .contains("platform:user:manage");
                            });
                });
    }

    /**
     * 验证内置管理员拥有全部叶子菜单权限，重复初始化不会重复写入或移除既有功能权限。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @Test
    void shouldProvisionAllLeafMenuPermissionsIdempotently() {
        provisioningService.provisionIfConfigured();
        int permissionCountBefore = permissionRepository
                .findByPlatformIdOrderByIdAsc("test-platform").size();
        int rolePermissionCountBefore = rolePermissionRepository
                .findByPlatformIdAndRoleId("test-platform", bootstrapRoleId()).size();

        provisioningService.provisionIfConfigured();

        assertThat(permissionRepository.findByPlatformIdOrderByIdAsc("test-platform"))
                .filteredOn(permission -> MenuPermissionCatalog.codes().contains(permission.getCode()))
                .extracting(permission -> permission.getCode())
                .containsExactlyInAnyOrderElementsOf(MenuPermissionCatalog.codes());
        assertThat(permissionRepository.findByPlatformIdOrderByIdAsc("test-platform"))
                .filteredOn(permission -> permission.getCode().equals("platform:user:manage"))
                .hasSize(1);
        assertThat(permissionRepository.findByPlatformIdOrderByIdAsc("test-platform"))
                .hasSize(permissionCountBefore);
        assertThat(rolePermissionRepository.findByPlatformIdAndRoleId(
                "test-platform", bootstrapRoleId()))
                .hasSize(rolePermissionCountBefore)
                .extracting(item -> permissionRepository.findById(item.getPermissionId())
                        .orElseThrow().getCode())
                .contains("platform:user:manage")
                .containsAll(MenuPermissionCatalog.codes());
    }

    /**
     * 获取预置管理员绑定的角色主键。
     *
     * @return 管理员角色主键
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    private UUID bootstrapRoleId() {
        return userRoleRepository.findByPlatformIdAndUserId(
                        "test-platform",
                        userRepository.findByPlatformIdAndUsername(
                                "test-platform", "bootstrap-admin").orElseThrow().getId())
                .get(0)
                .getRoleId();
    }

    /**
     * 开发环境启用同步时，已有管理员应更新为当前配置密码。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     */
    @Test
    void shouldSynchronizeExistingAdminPasswordWhenEnabled() {
        jdbcTemplate.update(
                "update platform_users set password_hash = ? where platform_id = ? and username = ?",
                passwordEncoder.encode("Legacy-Init-123"), "test-platform", "bootstrap-admin");

        provisioningService.provisionIfConfigured();

        assertThat(userRepository.findByPlatformIdAndUsername("test-platform", "bootstrap-admin"))
                .get()
                .satisfies(user -> assertThat(passwordEncoder.matches(
                        "Bootstrap-Init-123", user.getPasswordHash())).isTrue());
    }
}
