package com.nexumcraft.platform.auth.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.nexumcraft.platform.auth.config.AuthProperties;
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
}
