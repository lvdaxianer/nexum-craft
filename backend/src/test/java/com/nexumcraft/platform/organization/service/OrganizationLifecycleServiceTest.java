package com.nexumcraft.platform.organization.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.auth.repository.UserSessionRepository;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.organization.domain.Department;
import com.nexumcraft.platform.organization.domain.Role;
import com.nexumcraft.platform.organization.repository.DepartmentRepository;
import com.nexumcraft.platform.organization.repository.PermissionRepository;
import com.nexumcraft.platform.organization.repository.RolePermissionRepository;
import com.nexumcraft.platform.organization.repository.RoleRepository;
import com.nexumcraft.platform.organization.repository.UserRoleRepository;
import com.nexumcraft.platform.organization.web.CreateDepartmentRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 验证部门与角色生命周期的删除保护和逻辑删除语义。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
@ExtendWith(MockitoExtension.class)
class OrganizationLifecycleServiceTest {
    private static final String PLATFORM_ID = "test-platform";
    private static final UUID ACTOR_ID = UUID.randomUUID();
    private static final Instant NOW = Instant.parse("2026-12-15T00:00:00Z");

    @Mock private PlatformProperties platformProperties;
    @Mock private PlatformUserRepository userRepository;
    @Mock private UserSessionRepository sessionRepository;
    @Mock private DepartmentRepository departmentRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private PermissionRepository permissionRepository;
    @Mock private UserRoleRepository userRoleRepository;
    @Mock private RolePermissionRepository rolePermissionRepository;
    @Mock private AuditLogRepository auditLogRepository;
    @Mock private PasswordEncoder passwordEncoder;

    private OrganizationCommandService service;
    private AuthenticatedUser actor;

    @BeforeEach
    void setUp() {
        when(platformProperties.getPlatformId()).thenReturn(PLATFORM_ID);
        service = new OrganizationCommandService(
                platformProperties, userRepository, sessionRepository, departmentRepository,
                roleRepository, permissionRepository, userRoleRepository, rolePermissionRepository,
                auditLogRepository, passwordEncoder, null,
                Clock.fixed(NOW, ZoneOffset.UTC));
        actor = new AuthenticatedUser(ACTOR_ID, PLATFORM_ID, "admin", Set.of(), Set.of());
    }

    @Test
    void shouldCreateDepartmentWithinPlatform() {
        UUID parentId = UUID.randomUUID();
        Department parent = org.mockito.Mockito.mock(Department.class);
        when(parent.getId()).thenReturn(parentId);
        when(departmentRepository.findByPlatformIdAndId(PLATFORM_ID, parentId))
                .thenReturn(Optional.of(parent));
        Department created = org.mockito.Mockito.mock(Department.class);
        UUID createdId = UUID.randomUUID();
        when(created.getId()).thenReturn(createdId);
        when(created.getName()).thenReturn("后端组");
        when(created.getParentId()).thenReturn(parentId);
        when(created.getSortOrder()).thenReturn(2);
        when(departmentRepository.saveAndFlush(any(Department.class))).thenReturn(created);

        var result = service.createDepartment(
                actor, new CreateDepartmentRequest(parent.getId(), "后端组", 2));

        assertEquals("后端组", result.name());
        verify(departmentRepository).saveAndFlush(any(Department.class));
    }

    @Test
    void shouldRejectDeletingDepartmentWithMembers() {
        UUID departmentId = UUID.randomUUID();
        Department department = new Department(PLATFORM_ID, null, "研发中心", 1);
        when(departmentRepository.findByPlatformIdAndId(PLATFORM_ID, departmentId))
                .thenReturn(Optional.of(department));
        when(userRepository.countByPlatformIdAndDepartmentId(PLATFORM_ID, departmentId))
                .thenReturn(1L);

        OrganizationException exception = assertThrows(OrganizationException.class,
                () -> service.deleteDepartment(actor, departmentId));

        assertEquals(ApiErrorCode.ORGANIZATION_DELETE_BLOCKED, exception.getErrorCode());
    }

    @Test
    void shouldSoftDeleteRoleAndKeepRelations() {
        UUID roleId = UUID.randomUUID();
        Role role = new Role(PLATFORM_ID, "operator", "运营", "运营角色", false);
        when(roleRepository.findByPlatformIdAndIdIn(PLATFORM_ID, Set.of(roleId)))
                .thenReturn(java.util.List.of(role));
        when(userRoleRepository.countByPlatformIdAndRoleId(PLATFORM_ID, roleId)).thenReturn(0L);

        service.deleteRole(actor, roleId);

        assertEquals(true, role.isDeleted());
        verify(roleRepository).saveAndFlush(role);
    }

    @Test
    void shouldRejectDeletingBuiltInRole() {
        UUID roleId = UUID.randomUUID();
        Role role = new Role(PLATFORM_ID, "platform-admin", "平台管理员", "内置", true);
        when(roleRepository.findByPlatformIdAndIdIn(PLATFORM_ID, Set.of(roleId)))
                .thenReturn(java.util.List.of(role));

        OrganizationException exception = assertThrows(OrganizationException.class,
                () -> service.deleteRole(actor, roleId));

        assertEquals(ApiErrorCode.ORGANIZATION_BUILT_IN_PROTECTED, exception.getErrorCode());
    }
}
