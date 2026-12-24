package com.nexumcraft.platform.auth.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.nexumcraft.platform.auth.config.AuthProperties;
import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.organization.domain.Permission;
import com.nexumcraft.platform.organization.domain.Role;
import com.nexumcraft.platform.organization.repository.PermissionRepository;
import com.nexumcraft.platform.organization.repository.RolePermissionRepository;
import com.nexumcraft.platform.organization.repository.RoleRepository;
import com.nexumcraft.platform.organization.repository.UserRoleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 验证平台启动配置中的管理员密码不能绕过统一密码策略。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
class AdminProvisioningPasswordPolicyTest {
    /**
     * 生产管理员配置不完整时应在启动预置前失败，避免留下不可登录实例。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-24
     */
    @Test
    void shouldFailWhenRequiredAdminCredentialsAreIncomplete() {
        AuthProperties properties = new AuthProperties();
        properties.getAdmin().setRequired(true);
        AdminProvisioningService service = new AdminProvisioningService(
                mock(PlatformUserRepository.class),
                mock(PasswordEncoder.class),
                new PasswordPolicy(),
                properties,
                new PlatformProperties(),
                mock(RoleRepository.class),
                mock(UserRoleRepository.class),
                mock(PermissionRepository.class),
                mock(RolePermissionRepository.class));

        assertThatThrownBy(service::provisionIfConfigured)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Production admin credentials are required: "
                        + "NEXUM_AUTH_ADMIN_USERNAME and NEXUM_AUTH_ADMIN_PASSWORD");
    }

    /**
     * 弱配置密码应在访问数据库前阻止管理员预置。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldRejectWeakConfiguredAdminPassword() {
        AuthProperties properties = new AuthProperties();
        properties.getAdmin().setUsername("admin");
        properties.getAdmin().setPassword("admin-password");
        AdminProvisioningService service = new AdminProvisioningService(
                mock(PlatformUserRepository.class),
                mock(PasswordEncoder.class),
                new PasswordPolicy(),
                properties,
                new PlatformProperties(),
                mock(RoleRepository.class),
                mock(UserRoleRepository.class),
                mock(PermissionRepository.class),
                mock(RolePermissionRepository.class));

        assertThatThrownBy(service::provisionIfConfigured)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Configured admin password does not meet password policy");
    }

    /**
     * 未启用同步时，既有管理员密码应保持不变。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     */
    @Test
    void shouldKeepExistingAdminPasswordWhenSynchronizationIsDisabled() {
        PlatformUserRepository userRepository = mock(PlatformUserRepository.class);
        PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
        AuthProperties properties = new AuthProperties();
        properties.getAdmin().setUsername("admin");
        properties.getAdmin().setPassword("Thing@123456");
        PlatformProperties platformProperties = new PlatformProperties();
        platformProperties.setPlatformId("test-platform");
        PlatformUser existingUser = new PlatformUser(
                "test-platform", "admin", "legacy-hash", "平台管理员", null, UserStatus.ENABLED);
        when(userRepository.findByPlatformIdAndUsername("test-platform", "admin"))
                .thenReturn(Optional.of(existingUser));
        RoleRepository roleRepository = mock(RoleRepository.class);
        Role role = mock(Role.class);
        when(role.getId()).thenReturn(UUID.randomUUID());
        when(roleRepository.findByPlatformIdAndCode("test-platform", "platform-admin"))
                .thenReturn(Optional.of(role));
        PermissionRepository permissionRepository = mock(PermissionRepository.class);
        when(permissionRepository.findByPlatformIdAndCode(anyString(), anyString()))
                .thenReturn(Optional.empty());
        when(permissionRepository.saveAndFlush(any(Permission.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        RolePermissionRepository rolePermissionRepository = mock(RolePermissionRepository.class);
        when(rolePermissionRepository.findByPlatformIdAndRoleId(anyString(), any(UUID.class)))
                .thenReturn(List.of());
        AdminProvisioningService service = new AdminProvisioningService(
                userRepository,
                passwordEncoder,
                new PasswordPolicy(),
                properties,
                platformProperties,
                roleRepository,
                mock(UserRoleRepository.class),
                permissionRepository,
                rolePermissionRepository);

        service.provisionIfConfigured();

        verify(userRepository, never()).saveAndFlush(existingUser);
        verify(passwordEncoder, never()).encode("Thing@123456");
    }
}
