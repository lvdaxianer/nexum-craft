package com.nexumcraft.platform.organization.service;

import java.util.UUID;

import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.organization.domain.Department;
import com.nexumcraft.platform.organization.domain.Permission;
import com.nexumcraft.platform.organization.domain.Role;
import com.nexumcraft.platform.organization.domain.RolePermission;
import com.nexumcraft.platform.organization.domain.UserRole;
import com.nexumcraft.platform.organization.repository.DepartmentRepository;
import com.nexumcraft.platform.organization.repository.PermissionRepository;
import com.nexumcraft.platform.organization.repository.RoleRepository;
import com.nexumcraft.platform.organization.repository.RolePermissionRepository;
import com.nexumcraft.platform.organization.repository.UserRoleRepository;
import com.nexumcraft.platform.organization.web.DepartmentResponse;
import com.nexumcraft.platform.organization.web.PermissionResponse;
import com.nexumcraft.platform.organization.web.PermissionType;
import com.nexumcraft.platform.organization.web.RolePermissionResponse;
import com.nexumcraft.platform.organization.web.RoleResponse;
import com.nexumcraft.platform.organization.web.UserResponse;
import com.nexumcraft.platform.organization.security.MenuPermissionCatalog;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 平台范围内的组织目录查询服务。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Service
public class OrganizationQueryService {
    private final PlatformProperties platformProperties;
    private final DepartmentRepository departmentRepository;
    private final PlatformUserRepository userRepository;
    private final RoleRepository roleRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final PermissionRepository permissionRepository;
    private final UserRoleRepository userRoleRepository;

    /**
     * 创建组织查询服务。
     *
     * @param platformProperties 平台配置
     * @param departmentRepository 部门仓储
     * @param userRepository 用户仓储
     * @param roleRepository 角色仓储
     * @param rolePermissionRepository 角色权限仓储
     * @param permissionRepository 权限仓储
     * @param userRoleRepository 用户角色仓储
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public OrganizationQueryService(
            PlatformProperties platformProperties,
            DepartmentRepository departmentRepository,
            PlatformUserRepository userRepository,
            RoleRepository roleRepository,
            RolePermissionRepository rolePermissionRepository,
            PermissionRepository permissionRepository,
            UserRoleRepository userRoleRepository) {
        this.platformProperties = platformProperties;
        this.departmentRepository = departmentRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.rolePermissionRepository = rolePermissionRepository;
        this.permissionRepository = permissionRepository;
        this.userRoleRepository = userRoleRepository;
    }

    /**
     * 查询平台部门分页和子部门关系。
     *
     * @param page 页码
     * @param pageSize 页大小
     * @return 部门分页响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Transactional(readOnly = true)
    public PageResponse<DepartmentResponse> findDepartments(int page, int pageSize) {
        String platformId = platformProperties.getPlatformId();
        Pageable pageable = pageRequest(page, pageSize);
        Page<Department> result = departmentRepository
                .findByPlatformIdOrderBySortOrderAscIdAsc(platformId, pageable);
        List<Department> currentPage = result.getContent();
        Set<UUID> pageIds = currentPage.stream().map(Department::getId).collect(Collectors.toSet());
        Map<UUID, List<UUID>> children = pageIds.isEmpty()
                ? Map.of()
                : childrenByParent(departmentRepository
                        .findByPlatformIdAndParentIdInOrderByParentIdAscSortOrderAscIdAsc(
                                platformId, pageIds));
        Map<UUID, Long> memberCounts = memberCounts(result.getContent());
        List<DepartmentResponse> items = currentPage.stream()
                .map(department -> toDepartmentResponse(department, children, memberCounts))
                .toList();
        return PageResponse.of(items, page, pageSize, result.getTotalElements());
    }

    /**
     * 查询当前平台用户分页，部门筛选包含所有后代部门。
     *
     * @param departmentId 部门主键，可为空
     * @param page 页码
     * @param pageSize 页大小
     * @return 用户分页响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Transactional(readOnly = true)
    public PageResponse<UserResponse> findUsers(UUID departmentId, int page, int pageSize) {
        String platformId = platformProperties.getPlatformId();
        Pageable pageable = pageRequest(page, pageSize);
        Set<UUID> departmentScope = departmentScope(platformId, departmentId);
        Page<PlatformUser> result = findUserPage(platformId, departmentScope, pageable);
        List<PlatformUser> users = result.getContent();
        Map<UUID, String> departmentNames = departmentNames(platformId, users);
        Map<UUID, List<String>> roleNames = roleNames(platformId, users);
        Map<UUID, List<UUID>> roleIds = roleIds(platformId, users);
        List<UserResponse> items = users.stream()
                .map(user -> toUserResponse(user, departmentNames, roleNames, roleIds))
                .toList();
        return PageResponse.of(items, page, pageSize, result.getTotalElements());
    }

    /**
     * 查询当前平台角色分页。
     *
     * @param page 页码
     * @param pageSize 页大小
     * @return 角色分页响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Transactional(readOnly = true)
    public PageResponse<RoleResponse> findRoles(int page, int pageSize) {
        String platformId = platformProperties.getPlatformId();
        Page<Role> result = roleRepository.findByPlatformIdOrderByIdAsc(
                platformId, pageRequest(page, pageSize));
        Map<UUID, Long> memberCounts = roleMemberCounts(platformId, result.getContent());
        Map<UUID, Long> permissionCounts = rolePermissionCounts(platformId, result.getContent());
        List<RoleResponse> items = result.getContent().stream()
                .map(role -> toRoleResponse(role, memberCounts, permissionCounts))
                .toList();
        return PageResponse.of(items, page, pageSize, result.getTotalElements());
    }

    /**
     * 查询当前平台权限分页。
     *
     * @param page 页码
     * @param pageSize 页大小
     * @return 权限分页响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Transactional(readOnly = true)
    public PageResponse<PermissionResponse> findPermissions(int page, int pageSize) {
        String platformId = platformProperties.getPlatformId();
        Page<Permission> result = permissionRepository.findByPlatformIdOrderByIdAsc(
                platformId, pageRequest(page, pageSize));
        List<PermissionResponse> items = result.getContent().stream()
                .map(this::toPermissionResponse)
                .toList();
        return PageResponse.of(items, page, pageSize, result.getTotalElements());
    }

    /**
     * 查询当前平台角色已绑定的权限主键。
     *
     * @param roleId 角色主键
     * @return 角色权限响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @Transactional(readOnly = true)
    public RolePermissionResponse findRolePermissions(UUID roleId) {
        String platformId = platformProperties.getPlatformId();
        roleRepository.findByPlatformIdAndIdIn(platformId, List.of(roleId)).stream()
                .findFirst()
                .orElseThrow(() -> new OrganizationException(ApiErrorCode.NOT_FOUND));
        List<UUID> permissionIds = rolePermissionRepository
                .findByPlatformIdAndRoleId(platformId, roleId).stream()
                .map(RolePermission::getPermissionId)
                .toList();
        return new RolePermissionResponse(roleId, permissionIds);
    }

    /**
     * 将权限实体转换为带菜单元数据的目录响应。
     *
     * @param permission 权限实体
     * @return 权限目录响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    private PermissionResponse toPermissionResponse(Permission permission) {
        return MenuPermissionCatalog.definitions().stream()
                .filter(definition -> definition.code().equals(permission.getCode()))
                .findFirst()
                .map(definition -> new PermissionResponse(
                        permission.getId(), permission.getCode(), permission.getName(),
                        permission.getDescription(), PermissionType.MENU, definition.route(),
                        definition.groupCode(), definition.groupName()))
                .orElseGet(() -> new PermissionResponse(
                        permission.getId(), permission.getCode(), permission.getName(),
                        permission.getDescription(), PermissionType.ACTION, "", "", ""));
    }

    /**
     * 创建有界分页参数。
     *
     * @param page 页码
     * @param pageSize 页大小
     * @return Spring Data 分页参数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private Pageable pageRequest(int page, int pageSize) {
        return PageRequest.of(page - 1, pageSize);
    }

    /**
     * 按部门筛选用户并保持平台范围。
     *
     * @param platformId 平台标识
     * @param departmentScope 部门作用域
     * @param pageable 分页参数
     * @return 用户分页
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private Page<PlatformUser> findUserPage(
            String platformId, Set<UUID> departmentScope, Pageable pageable) {
        if (departmentScope.isEmpty()) {
            return userRepository.findByPlatformIdOrderByIdAsc(platformId, pageable);
        }
        return userRepository.findByPlatformIdAndDepartmentIdInOrderByIdAsc(
                platformId, departmentScope, pageable);
    }

    /**
     * 校验部门平台范围并收集全部后代部门。
     *
     * @param platformId 平台标识
     * @param departmentId 部门主键
     * @return 部门作用域，未指定部门时为空集合
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private Set<UUID> departmentScope(String platformId, UUID departmentId) {
        if (departmentId == null) {
            return Set.of();
        }
        departmentRepository.findByPlatformIdAndId(platformId, departmentId)
                .orElseThrow(() -> new OrganizationException(ApiErrorCode.NOT_FOUND));
        List<Department> departments = departmentRepository
                .findByPlatformIdOrderBySortOrderAscIdAsc(platformId);
        Map<UUID, List<UUID>> children = childrenByParent(departments);
        return collectDescendants(departmentId, children);
    }

    /**
     * 构造父部门到子部门的内存索引。
     *
     * @param departments 平台部门
     * @return 子部门索引
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private Map<UUID, List<UUID>> childrenByParent(List<Department> departments) {
        Map<UUID, List<UUID>> children = new LinkedHashMap<>();
        for (Department department : departments) {
            if (department.getParentId() != null) {
                children.computeIfAbsent(department.getParentId(), ignored -> new ArrayList<>())
                        .add(department.getId());
            }
        }
        return children;
    }

    /**
     * 使用访问集合遍历部门后代，避免异常数据形成无限循环。
     *
     * @param rootId 根部门主键
     * @param children 子部门索引
     * @return 根部门及全部后代
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private Set<UUID> collectDescendants(UUID rootId, Map<UUID, List<UUID>> children) {
        Set<UUID> result = new LinkedHashSet<>();
        Queue<UUID> pending = new ArrayDeque<>();
        pending.add(rootId);
        while (!pending.isEmpty()) {
            UUID current = pending.remove();
            if (!result.add(current)) {
                continue;
            }
            pending.addAll(children.getOrDefault(current, List.of()));
        }
        return result;
    }

    /**
     * 批量读取当前页部门的成员计数。
     *
     * @param departments 当前页部门
     * @return 部门到成员数的映射
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private Map<UUID, Long> memberCounts(List<Department> departments) {
        Set<UUID> ids = departments.stream().map(Department::getId).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        return userRepository.countMembersByPlatformIdAndDepartmentIdIn(
                        platformProperties.getPlatformId(), ids).stream()
                .collect(Collectors.toMap(
                        PlatformUserRepository.DepartmentMemberCount::getDepartmentId,
                        PlatformUserRepository.DepartmentMemberCount::getMemberCount));
    }

    /**
     * 将部门实体转换为公开响应。
     *
     * @param department 部门实体
     * @param children 子部门索引
     * @param memberCounts 成员计数
     * @return 部门响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private DepartmentResponse toDepartmentResponse(
            Department department,
            Map<UUID, List<UUID>> children,
            Map<UUID, Long> memberCounts) {
        return new DepartmentResponse(
                department.getId(), department.getName(), department.getParentId(),
                department.getSortOrder(), "", memberCounts.getOrDefault(department.getId(), 0L),
                children.getOrDefault(department.getId(), List.of()));
    }

    /**
     * 批量读取用户所属部门名称。
     *
     * @param platformId 平台标识
     * @param users 当前页用户
     * @return 部门名称映射
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private Map<UUID, String> departmentNames(String platformId, List<PlatformUser> users) {
        Set<UUID> ids = users.stream().map(PlatformUser::getDepartmentId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        return departmentRepository.findByPlatformIdAndIdIn(platformId, ids).stream()
                .collect(Collectors.toMap(Department::getId, Department::getName));
    }

    /**
     * 批量读取用户角色名称，避免逐用户查询数据库。
     *
     * @param platformId 平台标识
     * @param users 当前页用户
     * @return 用户角色名称映射
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private Map<UUID, List<String>> roleNames(String platformId, List<PlatformUser> users) {
        Set<UUID> userIds = users.stream().map(PlatformUser::getId).collect(Collectors.toSet());
        if (userIds.isEmpty()) {
            return Map.of();
        }
        List<UserRole> relations = userRoleRepository
                .findByPlatformIdAndUserIdIn(platformId, userIds);
        Set<UUID> roleIds = relations.stream().map(UserRole::getRoleId).collect(Collectors.toSet());
        if (roleIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, String> names = roleRepository.findByPlatformIdAndIdIn(platformId, roleIds)
                .stream().collect(Collectors.toMap(Role::getId, Role::getName));
        return relations.stream().collect(Collectors.groupingBy(
                UserRole::getUserId,
                LinkedHashMap::new,
                Collectors.mapping(relation -> names.get(relation.getRoleId()),
                        Collectors.filtering(java.util.Objects::nonNull, Collectors.toList()))));
    }

    /**
     * 批量读取用户所属角色主键，供编辑表单回填。
     *
     * @param platformId 平台标识
     * @param users 当前页用户
     * @return 用户到角色主键的映射
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    private Map<UUID, List<UUID>> roleIds(String platformId, List<PlatformUser> users) {
        Set<UUID> userIds = users.stream().map(PlatformUser::getId).collect(Collectors.toSet());
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return userRoleRepository.findByPlatformIdAndUserIdIn(platformId, userIds).stream()
                .collect(Collectors.groupingBy(
                        UserRole::getUserId,
                        LinkedHashMap::new,
                        Collectors.mapping(UserRole::getRoleId, Collectors.toList())));
    }

    /**
     * 将用户实体转换为公开响应。
     *
     * @param user 用户实体
     * @param departmentNames 部门名称映射
     * @param roleNames 角色名称映射
     * @return 用户响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private UserResponse toUserResponse(
            PlatformUser user,
            Map<UUID, String> departmentNames,
            Map<UUID, List<String>> roleNames,
            Map<UUID, List<UUID>> roleIds) {
        List<String> names = roleNames.getOrDefault(user.getId(), List.of());
        String status = user.getStatus() == UserStatus.ENABLED ? "active" : "disabled";
        String departmentName = user.getDepartmentId() == null ? ""
                : departmentNames.getOrDefault(user.getDepartmentId(), "");
        return new UserResponse(
                user.getId(), user.getDisplayName(), user.getUsername(), user.getEmail(), user.getDepartmentId(),
                departmentName,
                names.stream().findFirst().orElse(""), names,
                roleIds.getOrDefault(user.getId(), List.of()), status, "");
    }

    /**
     * 将角色实体转换为公开响应。
     *
     * @param role 角色实体
     * @return 角色响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private RoleResponse toRoleResponse(
            Role role, Map<UUID, Long> memberCounts, Map<UUID, Long> permissionCounts) {
        return new RoleResponse(
                role.getId(), role.getCode(), role.getName(), role.getDescription(),
                role.isBuiltIn(), roleScope(role), permissionCounts.getOrDefault(role.getId(), 0L),
                memberCounts.getOrDefault(role.getId(), 0L), roleAccent(role));
    }

    /**
     * 按是否内置派生角色作用域展示值。
     *
     * @param role 角色实体
     * @return 作用域展示值
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    private String roleScope(Role role) {
        return role.isBuiltIn() ? "平台级" : "组织级";
    }

    /**
     * 按是否内置派生角色展示色，避免前端色点缺失。
     *
     * @param role 角色实体
     * @return 展示色
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    private String roleAccent(Role role) {
        return role.isBuiltIn() ? "#6ee7b7" : "#93c5fd";
    }

    /** 批量统计当前页角色成员数量。 */
    private Map<UUID, Long> roleMemberCounts(String platformId, List<Role> roles) {
        Set<UUID> roleIds = roles.stream().map(Role::getId).collect(Collectors.toSet());
        if (roleIds.isEmpty()) {
            return Map.of();
        }
        return userRoleRepository.countMembersByPlatformIdAndRoleIdIn(platformId, roleIds).stream()
                .collect(Collectors.toMap(
                        UserRoleRepository.RoleMemberCount::getRoleId,
                        UserRoleRepository.RoleMemberCount::getMemberCount));
    }

    /** 批量统计当前页角色权限数量。 */
    private Map<UUID, Long> rolePermissionCounts(String platformId, List<Role> roles) {
        Set<UUID> roleIds = roles.stream().map(Role::getId).collect(Collectors.toSet());
        if (roleIds.isEmpty()) {
            return Map.of();
        }
        return rolePermissionRepository.countByPlatformIdAndRoleIdIn(platformId, roleIds).stream()
                .collect(Collectors.toMap(
                        RolePermissionRepository.RolePermissionCount::getRoleId,
                        RolePermissionRepository.RolePermissionCount::getPermissionCount));
    }
}
