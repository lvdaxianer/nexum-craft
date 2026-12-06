package com.nexumcraft.platform.auth.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import com.nexumcraft.platform.auth.config.AuthProperties;
import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.common.config.PlatformProperties;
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
        AdminProvisioningService service = new AdminProvisioningService(
                userRepository,
                passwordEncoder,
                new PasswordPolicy(),
                properties,
                platformProperties,
                mock(RoleRepository.class),
                mock(UserRoleRepository.class),
                mock(PermissionRepository.class),
                mock(RolePermissionRepository.class));

        service.provisionIfConfigured();

        verify(userRepository, never()).saveAndFlush(existingUser);
        verify(passwordEncoder, never()).encode("Thing@123456");
    }
}
