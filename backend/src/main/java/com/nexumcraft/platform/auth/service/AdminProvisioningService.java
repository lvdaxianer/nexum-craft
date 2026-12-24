package com.nexumcraft.platform.auth.service;

import java.util.Optional;

import com.nexumcraft.platform.auth.config.AuthProperties;
import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.organization.domain.Role;
import com.nexumcraft.platform.organization.domain.Permission;
import com.nexumcraft.platform.organization.domain.RolePermission;
import com.nexumcraft.platform.organization.repository.PermissionRepository;
import com.nexumcraft.platform.organization.repository.RolePermissionRepository;
import com.nexumcraft.platform.organization.domain.UserRole;
import com.nexumcraft.platform.organization.repository.RoleRepository;
import com.nexumcraft.platform.organization.repository.UserRoleRepository;
import com.nexumcraft.platform.organization.security.MenuPermissionCatalog;
import com.nexumcraft.platform.organization.security.MenuPermissionDefinition;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 按部署配置幂等预置首个管理员，不提供公开注册入口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Component
public class AdminProvisioningService implements ApplicationRunner {
    private final PlatformUserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final AuthProperties authProperties;
    private final PlatformProperties platformProperties;
    private final RoleRepository roleRepository;
    private final UserRoleRepository userRoleRepository;
    private final PermissionRepository permissionRepository;
    private final RolePermissionRepository rolePermissionRepository;

    /**
     * 创建管理员预置服务。
     *
     * @param userRepository 用户仓储
     * @param passwordEncoder 密码摘要器
     * @param passwordPolicy 密码策略
     * @param authProperties 认证配置
     * @param platformProperties 平台配置
     * @param roleRepository 角色仓储
     * @param userRoleRepository 用户角色仓储
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public AdminProvisioningService(
            PlatformUserRepository userRepository,
            PasswordEncoder passwordEncoder,
            PasswordPolicy passwordPolicy,
            AuthProperties authProperties,
            PlatformProperties platformProperties,
            RoleRepository roleRepository,
            UserRoleRepository userRoleRepository,
            PermissionRepository permissionRepository,
            RolePermissionRepository rolePermissionRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.authProperties = authProperties;
        this.platformProperties = platformProperties;
        this.roleRepository = roleRepository;
        this.userRoleRepository = userRoleRepository;
        this.permissionRepository = permissionRepository;
        this.rolePermissionRepository = rolePermissionRepository;
    }

    /**
     * 应用启动后执行一次管理员预置。
     *
     * @param arguments 应用启动参数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Override
    public void run(ApplicationArguments arguments) {
        provisionIfConfigured();
    }

    /**
     * 配置完整时创建管理员，按开关决定是否同步既有账号密码。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Transactional
    public void provisionIfConfigured() {
        AuthProperties.AdminProperties admin = authProperties.getAdmin();
        validateRequiredAdminConfig(admin);
        if (!hasCompleteAdminConfig(admin)) {
            return;
        }
        validateConfiguredPassword(admin);
        Optional<PlatformUser> existingAdmin = findAdmin(admin);
        Role adminRole = ensureAdminRole();
        ensureAdminPermissions(adminRole);
        if (existingAdmin.isEmpty()) {
            provisionAdmin(admin, adminRole);
            return;
        }
        PlatformUser user = existingAdmin.orElseThrow();
        synchronizePasswordIfEnabled(user, admin);
        ensureUserRole(user, adminRole);
    }

    /**
     * 在启动时校验显式管理员密码，避免平台以弱初始凭据启动。
     *
     * @param admin 管理员配置
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private void validateConfiguredPassword(AuthProperties.AdminProperties admin) {
        try {
            passwordPolicy.validate(admin.getUsername(), admin.getPassword());
        } catch (PasswordPolicyViolationException exception) {
            throw new IllegalStateException(
                    "Configured admin password does not meet password policy", exception);
        }
    }

    /**
     * 判断管理员配置是否具备用户名和密码。
     *
     * @param admin 管理员配置
     * @return 配置是否完整
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private boolean hasCompleteAdminConfig(AuthProperties.AdminProperties admin) {
        return StringUtils.hasText(admin.getUsername()) && StringUtils.hasText(admin.getPassword());
    }

    /**
     * 生产环境必须在任何数据库写入前提供完整管理员凭据。
     *
     * @param admin 管理员配置
     * @author lvdaxianer@yeah.net
     * @date 2026-12-24
     */
    private void validateRequiredAdminConfig(AuthProperties.AdminProperties admin) {
        // 生产环境配置不完整时必须阻止启动，避免实例进入不可登录状态。
        if (admin.isRequired() && !hasCompleteAdminConfig(admin)) {
            throw new IllegalStateException(
                    "Production admin credentials are required: "
                            + "NEXUM_AUTH_ADMIN_USERNAME and NEXUM_AUTH_ADMIN_PASSWORD");
        }
    }

    /**
     * 查找平台内同名管理员。
     *
     * @param admin 管理员配置
     * @return 已存在的管理员
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private Optional<PlatformUser> findAdmin(AuthProperties.AdminProperties admin) {
        return userRepository.findByPlatformIdAndUsername(
                platformProperties.getPlatformId(), admin.getUsername());
    }

    /**
     * 在显式启用时同步既有管理员密码，其他属性保持不变。
     *
     * @param existingAdmin 既有管理员
     * @param admin 当前管理员配置
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     */
    private void synchronizePasswordIfEnabled(
            PlatformUser existingAdmin, AuthProperties.AdminProperties admin) {
        if (!admin.isSyncPassword()) {
            return;
        }
        existingAdmin.changePasswordHash(passwordEncoder.encode(admin.getPassword()));
        userRepository.saveAndFlush(existingAdmin);
    }

    /**
     * 创建管理员并绑定内置管理员角色。
     *
     * @param admin 管理员配置
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private void provisionAdmin(AuthProperties.AdminProperties admin, Role role) {
        String passwordHash = passwordEncoder.encode(admin.getPassword());
        PlatformUser user = userRepository.saveAndFlush(new PlatformUser(
                platformProperties.getPlatformId(),
                admin.getUsername(),
                passwordHash,
                StringUtils.hasText(admin.getDisplayName())
                        ? admin.getDisplayName() : "平台管理员",
                null,
                UserStatus.ENABLED));
        ensureUserRole(user, role);
    }

    /**
     * 确保平台管理员与内置角色存在关联。
     *
     * @param user 管理员账号
     * @param role 内置管理员角色
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    private void ensureUserRole(PlatformUser user, Role role) {
        if (!userRoleRepository.existsByPlatformIdAndUserIdAndRoleId(
                platformProperties.getPlatformId(), user.getId(), role.getId())) {
            userRoleRepository.save(new UserRole(
                    platformProperties.getPlatformId(), user.getId(), role.getId()));
        }
    }

    /**
     * 获取或创建平台内置管理员角色。
     *
     * @return 内置管理员角色
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private Role ensureAdminRole() {
        return roleRepository.findByPlatformIdAndCode(
                        platformProperties.getPlatformId(), "platform-admin")
                .orElseGet(() -> roleRepository.saveAndFlush(new Role(
                        platformProperties.getPlatformId(),
                        "platform-admin",
                        "平台管理员",
                        "私有化平台初始管理员角色",
                        true)));
    }

    /**
     * 确保内置管理员具备既有功能权限和全部叶子菜单权限。
     *
     * @param role 管理员角色
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    private void ensureAdminPermissions(Role role) {
        String platformId = platformProperties.getPlatformId();
        Permission userManagementPermission = permissionRepository.findByPlatformIdAndCode(
                        platformId, "platform:user:manage")
                .orElseGet(() -> permissionRepository.saveAndFlush(new Permission(
                        platformId, "platform:user:manage", "用户管理",
                        "平台组织管理权限")));
        ensureRolePermission(role, userManagementPermission);
        for (MenuPermissionDefinition definition : MenuPermissionCatalog.definitions()) {
            Permission menuPermission = permissionRepository.findByPlatformIdAndCode(
                            platformId, definition.code())
                    .orElseGet(() -> permissionRepository.saveAndFlush(new Permission(
                            platformId,
                            definition.code(),
                            definition.name(),
                            definition.groupName() + " / " + definition.name() + " 菜单访问权限")));
            ensureRolePermission(role, menuPermission);
        }
    }

    /**
     * 幂等绑定单个权限，不影响角色已有的其他功能权限或自定义关系。
     *
     * @param role 目标角色
     * @param permission 目标权限
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    private void ensureRolePermission(Role role, Permission permission) {
        String platformId = platformProperties.getPlatformId();
        if (rolePermissionRepository.findByPlatformIdAndRoleId(platformId, role.getId())
                .stream().noneMatch(item -> item.getPermissionId().equals(permission.getId()))) {
            rolePermissionRepository.save(new RolePermission(
                    platformId, role.getId(), permission.getId()));
        }
    }
}
