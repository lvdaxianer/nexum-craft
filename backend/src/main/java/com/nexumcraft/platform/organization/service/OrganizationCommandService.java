package com.nexumcraft.platform.organization.service;

import java.util.UUID;

import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserSession;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.auth.repository.UserSessionRepository;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.auth.service.PasswordPolicy;
import com.nexumcraft.platform.auth.service.PasswordEncryptionService;
import com.nexumcraft.platform.auth.web.EncryptedPassword;
import com.nexumcraft.platform.auth.service.PasswordPolicyViolationException;
import com.nexumcraft.platform.audit.domain.AuditLog;
import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.common.web.TraceContext;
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
import com.nexumcraft.platform.organization.web.CreateUserRequest;
import com.nexumcraft.platform.organization.web.CreateDepartmentRequest;
import com.nexumcraft.platform.organization.web.CreateRoleRequest;
import com.nexumcraft.platform.organization.web.DepartmentResponse;
import com.nexumcraft.platform.organization.web.RolePermissionResponse;
import com.nexumcraft.platform.organization.web.RolePermissionUpdateRequest;
import com.nexumcraft.platform.organization.web.RoleResponse;
import com.nexumcraft.platform.organization.web.UpdateDepartmentRequest;
import com.nexumcraft.platform.organization.web.UpdateRoleRequest;
import com.nexumcraft.platform.organization.web.UpdateUserRequest;
import com.nexumcraft.platform.organization.web.UserResponse;
import com.nexumcraft.platform.organization.web.UserStatusRequest;
import java.time.Clock;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 平台组织管理写服务。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Service
public class OrganizationCommandService {
    private final PlatformProperties platformProperties;
    private final PlatformUserRepository userRepository;
    private final UserSessionRepository sessionRepository;
    private final DepartmentRepository departmentRepository;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final UserRoleRepository userRoleRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final AuditLogRepository auditLogRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final PasswordEncryptionService passwordEncryptionService;
    private final Clock clock;

    /**
     * 创建组织管理写服务。
     *
     * @param platformProperties 平台配置
     * @param userRepository 用户仓储
     * @param sessionRepository 会话仓储
     * @param departmentRepository 部门仓储
     * @param roleRepository 角色仓储
     * @param permissionRepository 权限仓储
     * @param userRoleRepository 用户角色仓储
     * @param rolePermissionRepository 角色权限仓储
     * @param auditLogRepository 审计仓储
     * @param passwordEncoder 密码摘要器
     * @param passwordPolicy 密码策略
     * @param passwordEncryptionService 密码应用层解密服务
     * @param clock 时间来源
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Autowired
    public OrganizationCommandService(
            PlatformProperties platformProperties,
            PlatformUserRepository userRepository,
            UserSessionRepository sessionRepository,
            DepartmentRepository departmentRepository,
            RoleRepository roleRepository,
            PermissionRepository permissionRepository,
            UserRoleRepository userRoleRepository,
            RolePermissionRepository rolePermissionRepository,
            AuditLogRepository auditLogRepository,
            PasswordEncoder passwordEncoder,
            PasswordPolicy passwordPolicy,
            PasswordEncryptionService passwordEncryptionService,
            Clock clock) {
        this.platformProperties = platformProperties;
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.departmentRepository = departmentRepository;
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.userRoleRepository = userRoleRepository;
        this.rolePermissionRepository = rolePermissionRepository;
        this.auditLogRepository = auditLogRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.passwordEncryptionService = passwordEncryptionService;
        this.clock = clock;
    }

    /**
     * 保留不涉及密码写操作的单元测试构造入口。
     *
     * @param platformProperties 平台配置
     * @param userRepository 用户仓储
     * @param sessionRepository 会话仓储
     * @param departmentRepository 部门仓储
     * @param roleRepository 角色仓储
     * @param permissionRepository 权限仓储
     * @param userRoleRepository 用户角色仓储
     * @param rolePermissionRepository 角色权限仓储
     * @param auditLogRepository 审计仓储
     * @param passwordEncoder 密码摘要器
     * @param passwordPolicy 密码策略
     * @param clock 时间来源
     */
    public OrganizationCommandService(
            PlatformProperties platformProperties,
            PlatformUserRepository userRepository,
            UserSessionRepository sessionRepository,
            DepartmentRepository departmentRepository,
            RoleRepository roleRepository,
            PermissionRepository permissionRepository,
            UserRoleRepository userRoleRepository,
            RolePermissionRepository rolePermissionRepository,
            AuditLogRepository auditLogRepository,
            PasswordEncoder passwordEncoder,
            PasswordPolicy passwordPolicy,
            Clock clock) {
        this(platformProperties, userRepository, sessionRepository, departmentRepository,
                roleRepository, permissionRepository, userRoleRepository, rolePermissionRepository,
                auditLogRepository, passwordEncoder, passwordPolicy, null, clock);
    }

    /**
     * 创建部门并记录审计事件。
     * @param actor 当前操作者
     * @param request 创建请求
     * @return 部门摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @Transactional
    public DepartmentResponse createDepartment(
            AuthenticatedUser actor, CreateDepartmentRequest request) {
        String platformId = platformId();
        validateDepartmentName(platformId, request.name(), null);
        validateParent(platformId, request.parentId(), null);
        Department department = departmentRepository.saveAndFlush(new Department(
                platformId, request.parentId(), request.name(), request.sortOrder()));
        audit(actor, "DEPARTMENT_CREATED", "DEPARTMENT", department.getId(), "SUCCESS", "{}");
        return departmentResponse(department);
    }

    /**
     * 更新部门并阻止形成循环层级。
     * @param actor 当前操作者
     * @param departmentId 部门主键
     * @param request 更新请求
     * @return 部门摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @Transactional
    public DepartmentResponse updateDepartment(
            AuthenticatedUser actor, UUID departmentId, UpdateDepartmentRequest request) {
        String platformId = platformId();
        Department department = findDepartment(platformId, departmentId);
        validateDepartmentName(platformId, request.name(), departmentId);
        validateParent(platformId, request.parentId(), departmentId);
        department.update(request.parentId(), request.name(), request.sortOrder());
        departmentRepository.saveAndFlush(department);
        audit(actor, "DEPARTMENT_UPDATED", "DEPARTMENT", departmentId, "SUCCESS", "{}");
        return departmentResponse(department);
    }

    /**
     * 逻辑删除没有成员和子部门的部门。
     * @param actor 当前操作者
     * @param departmentId 部门主键
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @Transactional
    public void deleteDepartment(AuthenticatedUser actor, UUID departmentId) {
        String platformId = platformId();
        Department department = findDepartment(platformId, departmentId);
        if (departmentRepository.existsByPlatformIdAndParentIdAndDeletedFalse(platformId, departmentId)
                || userRepository.countByPlatformIdAndDepartmentId(platformId, departmentId) > 0) {
            throw new OrganizationException(ApiErrorCode.ORGANIZATION_DELETE_BLOCKED);
        }
        department.softDelete(clock.instant(), actor.id());
        departmentRepository.saveAndFlush(department);
        audit(actor, "DEPARTMENT_DELETED", "DEPARTMENT", departmentId, "SUCCESS", "{}");
    }

    /**
     * 创建平台角色并记录审计事件。
     * @param actor 当前操作者
     * @param request 创建请求
     * @return 角色摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @Transactional
    public RoleResponse createRole(AuthenticatedUser actor, CreateRoleRequest request) {
        String platformId = platformId();
        ensureRoleCodeAvailable(platformId, request.code(), null);
        Role role = roleRepository.saveAndFlush(new Role(
                platformId, request.code(), request.name(), request.description(), false));
        audit(actor, "ROLE_CREATED", "ROLE", role.getId(), "SUCCESS", "{}");
        return roleResponse(role);
    }

    /**
     * 更新平台角色基础资料。
     * @param actor 当前操作者
     * @param roleId 角色主键
     * @param request 更新请求
     * @return 角色摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @Transactional
    public RoleResponse updateRole(AuthenticatedUser actor, UUID roleId, UpdateRoleRequest request) {
        String platformId = platformId();
        Role role = findRole(platformId, roleId);
        if (role.isBuiltIn()) {
            throw new OrganizationException(ApiErrorCode.ORGANIZATION_BUILT_IN_IMMUTABLE);
        }
        ensureRoleCodeAvailable(platformId, request.code(), roleId);
        role.update(request.code(), request.name(), request.description());
        roleRepository.saveAndFlush(role);
        audit(actor, "ROLE_UPDATED", "ROLE", roleId, "SUCCESS", "{}");
        return roleResponse(role);
    }

    /**
     * 逻辑删除未被使用的非内置角色并保留关联历史。
     * @param actor 当前操作者
     * @param roleId 角色主键
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @Transactional
    public void deleteRole(AuthenticatedUser actor, UUID roleId) {
        String platformId = platformId();
        Role role = findRole(platformId, roleId);
        if (role.isBuiltIn()) {
            throw new OrganizationException(ApiErrorCode.ORGANIZATION_BUILT_IN_PROTECTED);
        }
        if (userRoleRepository.countByPlatformIdAndRoleId(platformId, roleId) > 0) {
            throw new OrganizationException(ApiErrorCode.ORGANIZATION_DELETE_BLOCKED);
        }
        role.softDelete(clock.instant(), actor.id());
        roleRepository.saveAndFlush(role);
        audit(actor, "ROLE_DELETED", "ROLE", roleId, "SUCCESS", "{}");
    }

    /**
     * 创建启用用户并绑定初始角色。
     *
     * @param actor 操作者
     * @param request 创建请求
     * @return 用户摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Transactional
    public UserResponse createUser(AuthenticatedUser actor, CreateUserRequest request) {
        String platformId = platformId();
        String password;
        try {
            password = passwordEncryptionService.decrypt(request.password());
            passwordPolicy.validate(request.username(), password);
        } catch (PasswordPolicyViolationException exception) {
            throw new OrganizationException(ApiErrorCode.PASSWORD_POLICY_VIOLATION);
        }
        if (userRepository.existsByPlatformIdAndUsername(platformId, request.username())) {
            throw new OrganizationException(ApiErrorCode.CONFLICT);
        }
        Department department = findDepartment(platformId, request.departmentId());
        List<Role> roles = findRoles(platformId, request.roleIds());
        PlatformUser user = new PlatformUser(
                platformId, request.username(), passwordEncoder.encode(password),
                request.displayName(), department == null ? null : department.getId(),
                UserStatus.ENABLED);
        user.changeEmail(normalizeOptional(request.email()));
        user = userRepository.saveAndFlush(user);
        saveUserRoles(platformId, user, roles);
        audit(actor, "USER_CREATED", "USER", user.getId(), "SUCCESS",
                "{\"username\":\"" + request.username() + "\"}");
        return toUserResponse(user, department, roles);
    }

    /**
     * 更新用户展示资料、部门、角色和可选密码。
     *
     * @param actor 当前管理员
     * @param userId 目标用户主键
     * @param request 更新请求
     * @return 更新后的用户摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @Transactional
    public UserResponse updateUser(
            AuthenticatedUser actor, UUID userId, UpdateUserRequest request) {
        String platformId = platformId();
        PlatformUser user = findUser(platformId, userId);
        Department department = findDepartment(platformId, request.departmentId());
        List<Role> roles = findRoles(platformId, request.roleIds());
        ensureBuiltInRolesRetained(findUserRoles(platformId, userId), roles);
        updateUserDetails(user, department, request);
        replaceUserRoles(platformId, user, roles);
        audit(actor, "USER_UPDATED", "USER", userId, "SUCCESS", "{}");
        return toUserResponse(user, department, roles);
    }

    /**
     * 逻辑删除普通用户，保留用户实体和审计历史。
     *
     * @param actor 当前管理员
     * @param userId 目标用户主键
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @Transactional
    public void deleteUser(AuthenticatedUser actor, UUID userId) {
        String platformId = platformId();
        PlatformUser user = findUser(platformId, userId);
        if (userId.equals(actor.id()) || findUserRoles(platformId, userId).stream()
                .anyMatch(Role::isBuiltIn)) {
            throw new OrganizationException(ApiErrorCode.ORGANIZATION_BUILT_IN_PROTECTED);
        }
        user.softDelete(clock.instant(), actor.id());
        userRepository.saveAndFlush(user);
        userRoleRepository.deleteByPlatformIdAndUserId(platformId, userId);
        userRoleRepository.flush();
        revokeSessions(platformId, userId);
        audit(actor, "USER_DELETED", "USER", userId, "SUCCESS", "{}");
    }

    /**
     * 变更用户状态，禁用时撤销该用户全部会话。
     *
     * @param actor 操作者
     * @param userId 目标用户
     * @param request 状态请求
     * @return 用户摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Transactional
    public UserResponse changeUserStatus(
            AuthenticatedUser actor, UUID userId, UserStatusRequest request) {
        String platformId = platformId();
        PlatformUser user = findUser(platformId, userId);
        if (user.getStatus() != request.status()) {
            user.changeStatus(request.status());
            userRepository.saveAndFlush(user);
            if (request.status() == UserStatus.DISABLED) {
                revokeSessions(platformId, userId);
            }
            audit(actor, "USER_STATUS_CHANGED", "USER", userId, "SUCCESS",
                    "{\"status\":\"" + request.status().name() + "\"}");
        }
        Department department = findDepartment(platformId, user.getDepartmentId());
        return toUserResponse(user, department, findUserRoles(platformId, userId));
    }

    /**
     * 为用户分配角色，重复提交保持幂等。
     *
     * @param actor 操作者
     * @param userId 用户主键
     * @param roleId 角色主键
     * @return 用户摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Transactional
    public UserResponse assignUserRole(AuthenticatedUser actor, UUID userId, UUID roleId) {
        String platformId = platformId();
        PlatformUser user = findUser(platformId, userId);
        Role role = findRole(platformId, roleId);
        if (!userRoleRepository.existsByPlatformIdAndUserIdAndRoleId(platformId, userId, roleId)) {
            userRoleRepository.saveAndFlush(new UserRole(platformId, userId, roleId));
            audit(actor, "USER_ROLE_ASSIGNED", "USER", userId, "SUCCESS",
                    "{\"roleId\":" + roleId + "}");
        }
        Department department = findDepartment(platformId, user.getDepartmentId());
        return toUserResponse(user, department, findUserRoles(platformId, userId));
    }

    /**
     * 替换角色权限集合，重复提交保持幂等。
     *
     * @param actor 操作者
     * @param roleId 角色主键
     * @param request 权限集合请求
     * @return 角色权限摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Transactional
    public RolePermissionResponse replaceRolePermissions(
            AuthenticatedUser actor, UUID roleId, RolePermissionUpdateRequest request) {
        String platformId = platformId();
        Role role = findRole(platformId, roleId);
        if (role.isBuiltIn()) {
            throw new OrganizationException(ApiErrorCode.ORGANIZATION_BUILT_IN_IMMUTABLE);
        }
        List<UUID> permissionIds = distinctIds(request.permissionIds());
        List<Permission> permissions = findPermissions(platformId, permissionIds);
        Set<UUID> current = rolePermissionRepository.findByPlatformIdAndRoleId(platformId, roleId)
                .stream().map(RolePermission::getPermissionId).collect(Collectors.toSet());
        if (!current.equals(new HashSet<>(permissionIds))) {
            rolePermissionRepository.deleteByPlatformIdAndRoleId(platformId, roleId);
            rolePermissionRepository.flush();
            rolePermissionRepository.saveAll(permissionIds.stream()
                    .map(permissionId -> new RolePermission(platformId, roleId, permissionId))
                    .toList());
            rolePermissionRepository.flush();
            audit(actor, "ROLE_PERMISSIONS_REPLACED", "ROLE", roleId, "SUCCESS",
                    "{\"permissionCount\":" + permissions.size() + "}");
        }
        return new RolePermissionResponse(roleId, permissionIds);
    }

    private String platformId() {
        return platformProperties.getPlatformId();
    }

    private void validateDepartmentName(String platformId, String name, UUID ignoredId) {
        boolean duplicate = departmentRepository.findByPlatformIdAndName(platformId, name).stream()
                .anyMatch(item -> !item.getId().equals(ignoredId));
        if (duplicate) {
            throw new OrganizationException(ApiErrorCode.CONFLICT);
        }
    }

    private void validateParent(String platformId, UUID parentId, UUID departmentId) {
        if (parentId == null) {
            return;
        }
        if (parentId.equals(departmentId)) {
            throw new OrganizationException(ApiErrorCode.CONFLICT);
        }
        Department parent = departmentRepository.findByPlatformIdAndId(platformId, parentId)
                .orElseThrow(() -> new OrganizationException(ApiErrorCode.NOT_FOUND));
        Set<UUID> visited = new HashSet<>();
        while (parent != null && visited.add(parent.getId())) {
            if (parent.getId().equals(departmentId)) {
                throw new OrganizationException(ApiErrorCode.CONFLICT);
            }
            parent = parent.getParentId() == null ? null
                    : departmentRepository.findByPlatformIdAndId(platformId, parent.getParentId())
                            .orElse(null);
        }
    }

    private void ensureRoleCodeAvailable(String platformId, String code, UUID ignoredId) {
        boolean duplicate = roleRepository.findByPlatformIdAndCode(platformId, code)
                .map(item -> !item.getId().equals(ignoredId)).orElse(false);
        if (duplicate) {
            throw new OrganizationException(ApiErrorCode.CONFLICT);
        }
    }

    private DepartmentResponse departmentResponse(Department department) {
        return new DepartmentResponse(
                department.getId(), department.getName(), department.getParentId(),
                department.getSortOrder(), "", 0, List.of());
    }

    private RoleResponse roleResponse(Role role) {
        return new RoleResponse(
                role.getId(), role.getCode(), role.getName(), role.getDescription(),
                role.isBuiltIn(), role.isBuiltIn() ? "平台级" : "组织级", 0, 0,
                role.isBuiltIn() ? "#6ee7b7" : "#93c5fd");
    }

    private PlatformUser findUser(String platformId, UUID userId) {
        return userRepository.findByPlatformIdAndId(platformId, userId)
                .orElseThrow(() -> new OrganizationException(ApiErrorCode.NOT_FOUND));
    }

    private Department findDepartment(String platformId, UUID departmentId) {
        if (departmentId == null) {
            return null;
        }
        return departmentRepository.findByPlatformIdAndId(platformId, departmentId)
                .orElseThrow(() -> new OrganizationException(ApiErrorCode.NOT_FOUND));
    }

    private Role findRole(String platformId, UUID roleId) {
        return roleRepository.findByPlatformIdAndIdIn(platformId, Set.of(roleId)).stream()
                .findFirst()
                .orElseThrow(() -> new OrganizationException(ApiErrorCode.NOT_FOUND));
    }

    private List<Role> findRoles(String platformId, List<UUID> roleIds) {
        List<UUID> ids = distinctIds(roleIds);
        if (ids.isEmpty()) {
            return List.of();
        }
        List<Role> roles = roleRepository.findByPlatformIdAndIdIn(platformId, ids);
        if (roles.size() != ids.size()) {
            throw new OrganizationException(ApiErrorCode.NOT_FOUND);
        }
        return roles;
    }

    private List<Permission> findPermissions(String platformId, List<UUID> permissionIds) {
        if (permissionIds.isEmpty()) {
            return List.of();
        }
        List<Permission> permissions = permissionRepository
                .findByPlatformIdAndIdIn(platformId, permissionIds);
        if (permissions.size() != permissionIds.size()) {
            throw new OrganizationException(ApiErrorCode.NOT_FOUND);
        }
        return permissions;
    }

    private List<UUID> distinctIds(List<UUID> ids) {
        if (ids == null) {
            return List.of();
        }
        if (ids.stream().anyMatch(java.util.Objects::isNull)) {
            throw new OrganizationException(ApiErrorCode.VALIDATION_ERROR);
        }
        return new ArrayList<>(new java.util.LinkedHashSet<>(ids));
    }

    private void saveUserRoles(String platformId, PlatformUser user, List<Role> roles) {
        userRoleRepository.saveAll(roles.stream()
                .map(role -> new UserRole(platformId, user.getId(), role.getId()))
                .toList());
    }

    private void replaceUserRoles(String platformId, PlatformUser user, List<Role> roles) {
        Set<UUID> current = userRoleRepository.findByPlatformIdAndUserId(platformId, user.getId())
                .stream().map(UserRole::getRoleId).collect(Collectors.toSet());
        Set<UUID> target = roles.stream().map(Role::getId).collect(Collectors.toSet());
        if (current.equals(target)) {
            return;
        }
        userRoleRepository.deleteByPlatformIdAndUserId(platformId, user.getId());
        userRoleRepository.flush();
        saveUserRoles(platformId, user, roles);
        userRoleRepository.flush();
    }

    /**
     * 更新用户资料和可选密码。
     *
     * @param user 用户实体
     * @param department 目标部门
     * @param request 更新请求
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    private void updateUserDetails(
            PlatformUser user, Department department, UpdateUserRequest request) {
        if (request.password() != null) {
            updateUserPassword(user, request.password());
        }
        user.changeDisplayName(request.displayName());
        user.changeEmail(normalizeOptional(request.email()));
        user.changeDepartment(department == null ? null : department.getId());
        userRepository.saveAndFlush(user);
    }

    /**
     * 校验并更新用户密码。
     *
     * @param user 用户实体
     * @param password 新密码
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    private void updateUserPassword(PlatformUser user, EncryptedPassword passwordPayload) {
        String password = passwordEncryptionService.decrypt(passwordPayload);
        try {
            passwordPolicy.validate(user.getUsername(), password);
        } catch (PasswordPolicyViolationException exception) {
            throw new OrganizationException(ApiErrorCode.PASSWORD_POLICY_VIOLATION);
        }
        user.changePasswordHash(passwordEncoder.encode(password));
    }

    /**
     * 确保内置角色不会在编辑用户时被移除。
     *
     * @param currentRoles 当前角色
     * @param targetRoles 编辑后的角色
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    private void ensureBuiltInRolesRetained(
            List<Role> currentRoles, List<Role> targetRoles) {
        Set<UUID> targetRoleIds = targetRoles.stream().map(Role::getId).collect(Collectors.toSet());
        boolean removesBuiltInRole = currentRoles.stream().filter(Role::isBuiltIn)
                .anyMatch(role -> !targetRoleIds.contains(role.getId()));
        if (removesBuiltInRole) {
            throw new OrganizationException(ApiErrorCode.ORGANIZATION_BUILT_IN_PROTECTED);
        }
    }

    private void revokeSessions(String platformId, UUID userId) {
        List<UserSession> sessions = sessionRepository
                .findByPlatformIdAndUserId(platformId, userId);
        sessions.forEach(session -> session.revoke(clock.instant()));
        sessionRepository.saveAll(sessions);
    }

    private List<Role> findUserRoles(String platformId, UUID userId) {
        Set<UUID> roleIds = userRoleRepository.findByPlatformIdAndUserId(platformId, userId)
                .stream().map(UserRole::getRoleId).collect(Collectors.toSet());
        if (roleIds.isEmpty()) {
            return List.of();
        }
        return roleRepository.findByPlatformIdAndIdIn(platformId, roleIds);
    }

    private UserResponse toUserResponse(
            PlatformUser user, Department department, List<Role> roles) {
        List<String> roleNames = roles.stream().map(Role::getName).toList();
        List<UUID> roleIds = roles.stream().map(Role::getId).toList();
        return new UserResponse(
                user.getId(), user.getDisplayName(), user.getUsername(), user.getEmail(), user.getDepartmentId(),
                department == null ? "" : department.getName(),
                roleNames.stream().findFirst().orElse(""), roleNames, roleIds,
                user.getStatus() == UserStatus.ENABLED ? "active" : "disabled", "");
    }

    private String normalizeOptional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private void audit(
            AuthenticatedUser actor,
            String action,
            String targetType,
            UUID targetId,
            String result,
            String details) {
        auditLogRepository.save(new AuditLog(
                platformId(), actor.id(), actor.username(), action,
                targetType, targetId.toString(), result,
                TraceContext.current().orElse(""), details));
    }
}
