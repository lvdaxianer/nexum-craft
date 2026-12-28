package com.nexumcraft.platform.organization.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.organization.domain.Department;
import com.nexumcraft.platform.organization.repository.DepartmentRepository;
import com.nexumcraft.platform.organization.repository.PermissionRepository;
import com.nexumcraft.platform.organization.repository.RolePermissionRepository;
import com.nexumcraft.platform.organization.repository.RoleRepository;
import com.nexumcraft.platform.organization.repository.UserRoleRepository;
import com.nexumcraft.platform.organization.web.DepartmentResponse;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

/** 验证组织部门分页只读取当前页关系并批量组装响应。 */
class OrganizationQueryServiceTest {
    private static final String PLATFORM_ID = "platform-a";

    private DepartmentRepository departmentRepository;
    private PlatformUserRepository userRepository;
    private OrganizationQueryService service;

    @BeforeEach
    void setUp() {
        PlatformProperties properties = new PlatformProperties();
        properties.setPlatformId(PLATFORM_ID);
        departmentRepository = Mockito.mock(DepartmentRepository.class);
        userRepository = Mockito.mock(PlatformUserRepository.class);
        service = new OrganizationQueryService(
                properties,
                departmentRepository,
                userRepository,
                Mockito.mock(RoleRepository.class),
                Mockito.mock(RolePermissionRepository.class),
                Mockito.mock(PermissionRepository.class),
                Mockito.mock(UserRoleRepository.class));
    }

    /** 部门分页应通过当前页主键一次查询全部直属子部门。 */
    @Test
    void shouldBatchLoadChildrenForCurrentDepartmentPage() {
        UUID parentId = UUID.randomUUID();
        UUID childId = UUID.randomUUID();
        Department parent = department(parentId, null, "研发中心");
        Department child = department(childId, parentId, "后端组");
        when(departmentRepository.findByPlatformIdOrderBySortOrderAscIdAsc(
                eq(PLATFORM_ID), any())).thenReturn(new PageImpl<>(List.of(parent), PageRequest.of(0, 20), 1));
        when(departmentRepository.findByPlatformIdAndParentIdInOrderByParentIdAscSortOrderAscIdAsc(
                eq(PLATFORM_ID), eq(java.util.Set.of(parentId)))).thenReturn(List.of(child));
        when(userRepository.countMembersByPlatformIdAndDepartmentIdIn(
                eq(PLATFORM_ID), eq(java.util.Set.of(parentId)))).thenReturn(List.of());

        List<DepartmentResponse> items = service.findDepartments(1, 20).items();

        assertThat(items).singleElement().extracting(DepartmentResponse::children)
                .isEqualTo(List.of(childId));
        verify(departmentRepository).findByPlatformIdAndParentIdInOrderByParentIdAscSortOrderAscIdAsc(
                PLATFORM_ID, java.util.Set.of(parentId));
        verify(departmentRepository, never()).findByPlatformIdOrderBySortOrderAscIdAsc(PLATFORM_ID);
        verify(departmentRepository, never()).findByPlatformIdAndParentIdOrderBySortOrderAscIdAsc(
                any(), any());
    }

    /** 空部门页不应为了组装关系额外查询子部门。 */
    @Test
    void shouldNotLoadChildrenForEmptyDepartmentPage() {
        when(departmentRepository.findByPlatformIdOrderBySortOrderAscIdAsc(
                eq(PLATFORM_ID), any())).thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        assertThat(service.findDepartments(1, 20).items()).isEmpty();

        verify(departmentRepository, never()).findByPlatformIdAndParentIdInOrderByParentIdAscSortOrderAscIdAsc(
                any(), any());
        verify(userRepository, never()).countMembersByPlatformIdAndDepartmentIdIn(any(), any());
    }

    /**
     * 部门筛选应按每层 frontier 批量读取后代，不加载平台全部部门。
     */
    @Test
    void shouldBatchLoadDepartmentDescendantsByFrontier() {
        UUID rootId = UUID.randomUUID();
        UUID childId = UUID.randomUUID();
        Department root = department(rootId, null, "研发中心");
        Department child = department(childId, rootId, "后端组");
        when(departmentRepository.findByPlatformIdAndId(PLATFORM_ID, rootId))
                .thenReturn(Optional.of(root));
        when(departmentRepository.findByPlatformIdAndParentIdInOrderByParentIdAscSortOrderAscIdAsc(
                PLATFORM_ID, java.util.Set.of(rootId))).thenReturn(List.of(child));
        when(departmentRepository.findByPlatformIdAndParentIdInOrderByParentIdAscSortOrderAscIdAsc(
                PLATFORM_ID, java.util.Set.of(childId))).thenReturn(List.of());
        when(userRepository.findByPlatformIdAndDepartmentIdInOrderByIdAsc(
                eq(PLATFORM_ID), eq(java.util.Set.of(rootId, childId)), any()))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        assertThat(service.findUsers(rootId, 1, 20).items()).isEmpty();

        verify(departmentRepository, never()).findByPlatformIdOrderBySortOrderAscIdAsc(PLATFORM_ID);
    }

    private Department department(UUID id, UUID parentId, String name) {
        Department department = Mockito.mock(Department.class);
        when(department.getId()).thenReturn(id);
        when(department.getParentId()).thenReturn(parentId);
        when(department.getName()).thenReturn(name);
        when(department.getSortOrder()).thenReturn(1);
        return department;
    }
}
