package com.nexumcraft.platform.auth.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.organization.repository.PermissionRepository;
import com.nexumcraft.platform.organization.repository.RolePermissionRepository;
import com.nexumcraft.platform.organization.repository.UserRoleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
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
    "nexum.auth.admin.display-name=初始管理员"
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
                                assertThat(rolePermissionRepository
                                        .findByPlatformIdAndRoleId(
                                                "test-platform", userRole.getRoleId()))
                                        .singleElement()
                                        .extracting(item -> permissionRepository.findById(
                                                item.getPermissionId()).orElseThrow().getCode())
                                        .isEqualTo("platform:user:manage");
                            });
                });
    }
}
