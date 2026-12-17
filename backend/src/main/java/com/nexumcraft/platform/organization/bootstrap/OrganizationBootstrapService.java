package com.nexumcraft.platform.organization.bootstrap;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.auth.config.AuthProperties;
import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.auth.service.PasswordPolicy;
import com.nexumcraft.platform.auth.service.PasswordPolicyViolationException;
import com.nexumcraft.platform.common.config.PlatformProperties;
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
import com.nexumcraft.platform.organization.security.MenuPermissionDefinition;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 在组织表为空或缺少内置记录时加载可编辑的默认组织数据。
 * 初始化只作用于当前平台，名称和权限描述来自版本化 JSON，密码来自外部配置。
 * 启动过程在单个事务内完成，任何结构错误或密码策略错误都会阻止半成品数据落库。
 * 部门按父部门顺序创建，以便 JSON 可以表达未来的多级组织树。
 * 已存在的组织实体只补齐缺失的内置关系，不删除或覆盖业务数据。
 * 管理员的通配权限在运行时展开为当前菜单目录和用户管理权限。
 * 开发者只绑定 JSON 声明的叶子菜单，API 授权仍由集中式策略逐请求校验。
 * 未配置完整凭据的账号会被跳过，不生成不可登录的明文回退用户。
 * 该服务不暴露 HTTP 入口，配置文件读取失败时直接快速失败。
 * 启动重复执行时通过平台、部门名称、角色编码和用户名分别定位既有记录。
 * 用户密码只在内存中用于校验和摘要化，异常消息不包含密码内容。
 * 部门父子关系错误会被识别为配置错误，而不是静默创建孤立部门。
 * 角色权限关系使用集合去重，避免重复启动产生重复授权记录。
 * 空凭据只跳过对应用户，不影响根部门和角色等非敏感组织数据初始化。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class OrganizationBootstrapService implements ApplicationRunner {
    private static final String DATA_RESOURCE = "organization/bootstrap.json";
    private static final String ALL_PERMISSIONS = "*";
    private static final String USER_MANAGEMENT = "platform:user:manage";
    private static final String ADMIN_CREDENTIAL = "admin";
    private static final String DEVELOPER_CREDENTIAL = "developer";
    private static final String DEFAULT_PERMISSION_DESCRIPTION = "组织初始化权限";
    private static final int DEFAULT_SORT_ORDER = 0;

    private final ObjectMapper objectMapper;
    private final DepartmentRepository departmentRepository;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final PlatformUserRepository userRepository;
    private final UserRoleRepository userRoleRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final AuthProperties authProperties;
    private final PlatformProperties platformProperties;

    /**
     * 创建组织初始化服务。
     *
     * @param objectMapper JSON 解析器
     * @param departmentRepository 部门仓储
     * @param roleRepository 角色仓储
     * @param permissionRepository 权限仓储
     * @param rolePermissionRepository 角色权限仓储
     * @param userRepository 用户仓储
     * @param userRoleRepository 用户角色仓储
     * @param passwordEncoder 密码摘要器
     * @param passwordPolicy 密码策略
     * @param authProperties 认证配置
     * @param platformProperties 平台配置
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    public OrganizationBootstrapService(
            ObjectMapper objectMapper,
            DepartmentRepository departmentRepository,
            RoleRepository roleRepository,
            PermissionRepository permissionRepository,
            RolePermissionRepository rolePermissionRepository,
            PlatformUserRepository userRepository,
            UserRoleRepository userRoleRepository,
            PasswordEncoder passwordEncoder,
            PasswordPolicy passwordPolicy,
            AuthProperties authProperties,
            PlatformProperties platformProperties) {
        this.objectMapper = objectMapper;
        this.departmentRepository = departmentRepository;
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.rolePermissionRepository = rolePermissionRepository;
        this.userRepository = userRepository;
        this.userRoleRepository = userRoleRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.authProperties = authProperties;
        this.platformProperties = platformProperties;
    }

    /**
     * 应用启动后执行组织数据初始化。
     *
     * @param arguments 应用启动参数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @Override
    @Transactional
    public void run(ApplicationArguments arguments) {
        bootstrapIfConfigured();
    }

    /**
     * 按当前平台的组织数据状态幂等加载 JSON 默认数据。
     */
    @Transactional
    public void bootstrapIfConfigured() {
        OrganizationBootstrapData data = readData();
        Map<String, Department> departments = ensureDepartments(data.departments());
        Map<String, Role> roles = ensureRoles(data.roles());
        ensureUsers(data.users(), departments, roles);
    }

    /**
     * 从 classpath 读取可编辑初始化数据。
     *
     * @return 初始化数据
     */
    private OrganizationBootstrapData readData() {
        ClassPathResource resource = new ClassPathResource(DATA_RESOURCE);
        try (InputStream inputStream = resource.getInputStream()) {
            return objectMapper.readValue(inputStream, OrganizationBootstrapData.class);
        } catch (IOException exception) {
            throw new IllegalStateException("Failed to load organization bootstrap data", exception);
        }
    }

    /**
     * 幂等确保 JSON 中声明的部门存在。
     *
     * @param definitions 部门定义
     * @return 按 JSON 键索引的部门
     */
    private Map<String, Department> ensureDepartments(
            List<OrganizationBootstrapData.DepartmentData> definitions) {
        String platformId = platformId();
        Map<String, Department> departments = loadDepartments(definitions, platformId);
        List<OrganizationBootstrapData.DepartmentData> pending = new ArrayList<>(definitions);
        createMissingDepartments(pending, departments, platformId);
        return departments;
    }

    /**
     * 读取已存在的初始化部门。
     *
     * @param definitions 部门定义
     * @param platformId 平台标识
     * @return 按 JSON 键索引的已存在部门
     */
    private Map<String, Department> loadDepartments(
            List<OrganizationBootstrapData.DepartmentData> definitions, String platformId) {
        Map<String, Department> departments = new HashMap<>(definitions.size());
        for (OrganizationBootstrapData.DepartmentData definition : definitions) {
            requireText(definition.key(), "department key");
            requireText(definition.name(), "department name");
            departmentRepository.findByPlatformIdAndName(platformId, definition.name())
                    .stream()
                    .findFirst()
                    .ifPresent(department -> departments.put(definition.key(), department));
        }
        return departments;
    }

    /**
     * 按父子顺序创建缺失部门。
     *
     * @param pending 尚未创建的部门
     * @param departments 已解析部门
     * @param platformId 平台标识
     */
    private void createMissingDepartments(
            List<OrganizationBootstrapData.DepartmentData> pending,
            Map<String, Department> departments,
            String platformId) {
        while (!pending.isEmpty()) {
            OrganizationBootstrapData.DepartmentData definition = pending.stream()
                    .filter(item -> item.parentKey() == null
                            || departments.containsKey(item.parentKey()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException(
                            "Invalid organization bootstrap department hierarchy"));
            pending.remove(definition);
            if (!departments.containsKey(definition.key())) {
                departments.put(definition.key(), createDepartment(definition, departments, platformId));
            }
        }
    }

    /**
     * 创建单个部门并解析其父部门。
     *
     * @param definition 部门定义
     * @param departments 已解析部门
     * @param platformId 平台标识
     * @return 已持久化部门
     */
    private Department createDepartment(
            OrganizationBootstrapData.DepartmentData definition,
            Map<String, Department> departments,
            String platformId) {
        UUID parentId = definition.parentKey() == null
                ? null : departments.get(definition.parentKey()).getId();
        int sortOrder = definition.sortOrder() == null
                ? DEFAULT_SORT_ORDER : definition.sortOrder();
        return departmentRepository.saveAndFlush(new Department(
                platformId, parentId, definition.name(), sortOrder));
    }

    /**
     * 幂等确保 JSON 中声明的角色及权限存在。
     *
     * @param definitions 角色定义
     * @return 按角色编码索引的角色
     */
    private Map<String, Role> ensureRoles(List<OrganizationBootstrapData.RoleData> definitions) {
        String platformId = platformId();
        Map<String, Role> roles = new HashMap<>(definitions.size());
        Map<String, Permission> permissions = loadPermissions();
        for (OrganizationBootstrapData.RoleData definition : definitions) {
            Role role = loadOrCreateRole(definition, platformId);
            roles.put(definition.code(), role);
            ensureRolePermissions(role, definition.permissionCodes(), permissions);
        }
        return roles;
    }

    /**
     * 查询或创建角色。
     *
     * @param definition 角色定义
     * @param platformId 平台标识
     * @return 角色实体
     */
    private Role loadOrCreateRole(
            OrganizationBootstrapData.RoleData definition, String platformId) {
        requireText(definition.code(), "role code");
        requireText(definition.name(), "role name");
        return roleRepository.findByPlatformIdAndCode(platformId, definition.code())
                .orElseGet(() -> roleRepository.saveAndFlush(new Role(
                        platformId, definition.code(), definition.name(),
                        definition.description(), definition.builtIn())));
    }

    /**
     * 预加载当前平台权限，减少初始化过程中的重复查询。
     *
     * @return 按权限编码索引的权限
     */
    private Map<String, Permission> loadPermissions() {
        return permissionRepository.findByPlatformIdOrderByIdAsc(platformId()).stream()
                .collect(Collectors.toMap(
                        Permission::getCode, permission -> permission, (left, right) -> left,
                        HashMap::new));
    }

    /**
     * 幂等补齐角色权限关系。
     *
     * @param role 角色实体
     * @param configuredCodes JSON 配置权限
     * @param permissions 已加载权限
     */
    private void ensureRolePermissions(
            Role role,
            List<String> configuredCodes,
            Map<String, Permission> permissions) {
        Set<String> permissionCodes = permissionCodes(configuredCodes);
        Set<UUID> assignedPermissionIds = rolePermissionIds(role);
        for (String permissionCode : permissionCodes) {
            ensureRolePermission(role, permissionCode, permissions, assignedPermissionIds);
        }
    }

    /**
     * 展开角色配置中的权限编码。
     *
     * @param configuredCodes JSON 配置权限
     * @return 去重后的权限编码
     */
    private Set<String> permissionCodes(List<String> configuredCodes) {
        Set<String> permissionCodes = new LinkedHashSet<>(configuredCodes.size());
        if (configuredCodes.contains(ALL_PERMISSIONS)) {
            permissionCodes.add(USER_MANAGEMENT);
            permissionCodes.addAll(MenuPermissionCatalog.codes());
        } else {
            permissionCodes.addAll(configuredCodes);
        }
        return permissionCodes;
    }

    /**
     * 确保一个角色拥有指定权限。
     *
     * @param role 角色实体
     * @param permissionCode 权限编码
     * @param permissions 已加载权限
     * @param assignedPermissionIds 已分配权限主键
     */
    private void ensureRolePermission(
            Role role,
            String permissionCode,
            Map<String, Permission> permissions,
            Set<UUID> assignedPermissionIds) {
        requireText(permissionCode, "permission code");
        Permission permission = permissions.computeIfAbsent(permissionCode,
                key -> permissionRepository.saveAndFlush(new Permission(
                        platformId(), key, permissionName(key), DEFAULT_PERMISSION_DESCRIPTION)));
        if (assignedPermissionIds.add(permission.getId())) {
            rolePermissionRepository.save(new RolePermission(
                    platformId(), role.getId(), permission.getId()));
        }
    }

    /**
     * 读取角色已有权限主键。
     *
     * @param role 角色实体
     * @return 已分配权限主键
     */
    private Set<UUID> rolePermissionIds(Role role) {
        return rolePermissionRepository.findByPlatformIdAndRoleId(platformId(), role.getId())
                .stream()
                .map(item -> item.getPermissionId())
                .collect(Collectors.toCollection(HashSet::new));
    }

    /**
     * 根据权限编码解析展示名称。
     *
     * @param permissionCode 权限编码
     * @return 权限名称
     */
    private String permissionName(String permissionCode) {
        if (USER_MANAGEMENT.equals(permissionCode)) {
            return "用户管理";
        }
        return MenuPermissionCatalog.definitions().stream()
                .filter(definition -> definition.code().equals(permissionCode))
                .map(MenuPermissionDefinition::name)
                .findFirst()
                .orElse(permissionCode);
    }

    /**
     * 幂等确保 JSON 中声明的内置用户存在。
     *
     * @param definitions 用户定义
     * @param departments 已解析部门
     * @param roles 已解析角色
     */
    private void ensureUsers(
            List<OrganizationBootstrapData.UserData> definitions,
            Map<String, Department> departments,
            Map<String, Role> roles) {
        Set<String> usernames = new HashSet<>(definitions.size());
        for (OrganizationBootstrapData.UserData definition : definitions) {
            ensureUser(definition, departments, roles, usernames);
        }
    }

    /**
     * 确保单个内置用户及其角色关系存在。
     *
     * @param definition 用户定义
     * @param departments 已解析部门
     * @param roles 已解析角色
     * @param usernames 本次初始化已使用的用户名
     */
    private void ensureUser(
            OrganizationBootstrapData.UserData definition,
            Map<String, Department> departments,
            Map<String, Role> roles,
            Set<String> usernames) {
        Optional<BuiltinCredential> configured = credential(definition.credentialKey());
        if (configured.isEmpty()) {
            return;
        }
        BuiltinCredential resolved = configured.orElseThrow();
        validateUniqueCredential(resolved, usernames);
        validateCredential(definition.credentialKey(), resolved);
        Department department = requireDepartment(definition, departments);
        List<Role> userRoles = resolveRoles(definition, roles);
        PlatformUser user = findOrCreateUser(resolved, definition, department);
        updateUser(user, resolved, department);
        ensureUserRoles(user, userRoles);
    }

    /**
     * 校验初始化用户的用户名唯一性。
     *
     * @param credential 认证配置
     * @param usernames 本次初始化已使用的用户名
     */
    private void validateUniqueCredential(
            BuiltinCredential credential, Set<String> usernames) {
        if (!usernames.add(credential.username())) {
            throw new IllegalStateException("Duplicate organization bootstrap username");
        }
    }

    /**
     * 解析用户所属部门。
     *
     * @param definition 用户定义
     * @param departments 已解析部门
     * @return 用户部门
     */
    private Department requireDepartment(
            OrganizationBootstrapData.UserData definition,
            Map<String, Department> departments) {
        Department department = departments.get(definition.departmentKey());
        if (department == null) {
            throw new IllegalStateException("Missing organization bootstrap department");
        }
        return department;
    }

    /**
     * 解析用户角色并拒绝不存在的角色引用。
     *
     * @param definition 用户定义
     * @param roles 已解析角色
     * @return 用户角色
     */
    private List<Role> resolveRoles(
            OrganizationBootstrapData.UserData definition,
            Map<String, Role> roles) {
        return definition.roleCodes().stream()
                .map(roleCode -> requireRole(roles, roleCode))
                .toList();
    }

    /**
     * 解析一个角色引用。
     *
     * @param roles 已解析角色
     * @param roleCode 角色编码
     * @return 角色实体
     */
    private Role requireRole(Map<String, Role> roles, String roleCode) {
        Role role = roles.get(roleCode);
        if (role == null) {
            throw new IllegalStateException("Missing organization bootstrap role");
        }
        return role;
    }

    /**
     * 查询或创建内置用户。
     *
     * @param credential 认证配置
     * @param definition 用户定义
     * @param department 用户部门
     * @return 用户实体
     */
    private PlatformUser findOrCreateUser(
            BuiltinCredential credential,
            OrganizationBootstrapData.UserData definition,
            Department department) {
        return userRepository.findByPlatformIdAndUsername(
                        platformId(), credential.username())
                .orElseGet(() -> userRepository.saveAndFlush(new PlatformUser(
                        platformId(), credential.username(),
                        passwordEncoder.encode(credential.password()),
                        resolveDisplayName(credential, definition), department.getId(),
                        UserStatus.ENABLED)));
    }

    /**
     * 补齐用户部门和可选密码同步。
     *
     * @param user 用户实体
     * @param credential 认证配置
     * @param department 用户部门
     */
    private void updateUser(
            PlatformUser user, BuiltinCredential credential, Department department) {
        boolean changed = assignDepartmentIfMissing(user, department);
        if (credential.syncPassword()) {
            user.changePasswordHash(passwordEncoder.encode(credential.password()));
            changed = true;
        }
        if (changed) {
            userRepository.saveAndFlush(user);
        }
    }

    /**
     * 仅为缺失部门归属的既有账号补齐部门。
     *
     * @param user 用户实体
     * @param department 用户部门
     * @return 是否发生变更
     */
    private boolean assignDepartmentIfMissing(PlatformUser user, Department department) {
        if (user.getDepartmentId() != null) {
            return false;
        }
        user.changeDepartment(department.getId());
        return true;
    }

    /**
     * 确保用户拥有 JSON 中配置的角色。
     *
     * @param user 用户实体
     * @param userRoles 用户角色
     */
    private void ensureUserRoles(PlatformUser user, List<Role> userRoles) {
        for (Role role : userRoles) {
            ensureUserRole(user, role);
        }
    }

    /**
     * 校验配置账号密码是否符合平台密码策略。
     *
     * @param credentialKey 配置账号键
     * @param credential 认证配置
     */
    private void validateCredential(String credentialKey, BuiltinCredential credential) {
        try {
            passwordPolicy.validate(credential.username(), credential.password());
        } catch (PasswordPolicyViolationException exception) {
            throw new IllegalStateException(
                    "Configured " + credentialKey + " password does not meet password policy",
                    exception);
        }
    }

    /**
     * 按 JSON 账号键读取外部配置的认证信息。
     *
     * @param credentialKey 配置账号键
     * @return 完整认证配置，未配置时为空
     */
    private Optional<BuiltinCredential> credential(String credentialKey) {
        if (ADMIN_CREDENTIAL.equals(credentialKey)) {
            AuthProperties.AdminProperties admin = authProperties.getAdmin();
            return completeCredential(admin.getUsername(), admin.getPassword(),
                    admin.getDisplayName(), admin.isSyncPassword());
        }
        if (DEVELOPER_CREDENTIAL.equals(credentialKey)) {
            AuthProperties.DeveloperProperties developer = authProperties.getDeveloper();
            return completeCredential(developer.getUsername(), developer.getPassword(),
                    developer.getDisplayName(), developer.isSyncPassword());
        }
        throw new IllegalStateException("Unsupported organization bootstrap credential");
    }

    /**
     * 仅在用户名和密码都存在时构造认证配置。
     *
     * @param username 用户名
     * @param password 密码
     * @param displayName 展示名称
     * @param syncPassword 是否同步既有密码
     * @return 完整认证配置
     */
    private Optional<BuiltinCredential> completeCredential(
            String username, String password, String displayName, boolean syncPassword) {
        if (!StringUtils.hasText(username) || !StringUtils.hasText(password)) {
            return Optional.empty();
        }
        return Optional.of(new BuiltinCredential(
                username, password, displayName, syncPassword));
    }

    /**
     * 解析用户展示名称，外部配置优先于 JSON 回退值。
     *
     * @param credential 认证配置
     * @param definition 用户定义
     * @return 用户展示名称
     */
    private String resolveDisplayName(
            BuiltinCredential credential, OrganizationBootstrapData.UserData definition) {
        if (StringUtils.hasText(credential.displayName())) {
            return credential.displayName();
        }
        if (StringUtils.hasText(definition.displayName())) {
            return definition.displayName();
        }
        return credential.username();
    }

    /**
     * 幂等确保用户角色关系存在。
     *
     * @param user 用户实体
     * @param role 角色实体
     */
    private void ensureUserRole(PlatformUser user, Role role) {
        if (!userRoleRepository.existsByPlatformIdAndUserIdAndRoleId(
                platformId(), user.getId(), role.getId())) {
            userRoleRepository.save(new UserRole(platformId(), user.getId(), role.getId()));
        }
    }

    /**
     * 返回当前平台标识。
     *
     * @return 平台标识
     */
    private String platformId() {
        return platformProperties.getPlatformId();
    }

    /**
     * 校验初始化配置中的必填文本。
     *
     * @param value 配置值
     * @param field 字段名称
     */
    private void requireText(String value, String field) {
        if (!StringUtils.hasText(value)) {
            throw new IllegalStateException("Invalid organization bootstrap " + field);
        }
    }

    private record BuiltinCredential(
            String username,
            String password,
            String displayName,
            boolean syncPassword) {
    }
}
