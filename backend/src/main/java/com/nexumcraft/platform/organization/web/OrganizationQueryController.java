package com.nexumcraft.platform.organization.web;

import java.util.UUID;

import com.nexumcraft.platform.common.api.ApiResponse;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.organization.service.OrganizationQueryService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台组织目录只读查询接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@RestController
@Validated
@RequestMapping("/api/v1/organization")
public class OrganizationQueryController {
    private static final int MAX_PAGE_SIZE = 100;
    private final OrganizationQueryService queryService;

    /**
     * 创建组织查询控制器。
     *
     * @param queryService 组织查询服务
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public OrganizationQueryController(OrganizationQueryService queryService) {
        this.queryService = queryService;
    }

    /**
     * 查询平台部门分页树。
     *
     * @param page 页码
     * @param pageSize 页大小
     * @return 部门分页响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @GetMapping("/departments")
    public ApiResponse<PageResponse<DepartmentResponse>> departments(
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(MAX_PAGE_SIZE) int pageSize) {
        return ApiResponse.success(queryService.findDepartments(page, pageSize));
    }

    /**
     * 查询平台用户分页。
     *
     * @param departmentId 部门主键，可为空
     * @param page 页码
     * @param pageSize 页大小
     * @return 用户分页响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @GetMapping("/users")
    public ApiResponse<PageResponse<UserResponse>> users(
            @RequestParam(required = false) UUID departmentId,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(MAX_PAGE_SIZE) int pageSize) {
        return ApiResponse.success(queryService.findUsers(departmentId, page, pageSize));
    }

    /**
     * 查询平台角色分页。
     *
     * @param page 页码
     * @param pageSize 页大小
     * @return 角色分页响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @GetMapping("/roles")
    public ApiResponse<PageResponse<RoleResponse>> roles(
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(MAX_PAGE_SIZE) int pageSize) {
        return ApiResponse.success(queryService.findRoles(page, pageSize));
    }

    /**
     * 查询平台权限分页。
     *
     * @param page 页码
     * @param pageSize 页大小
     * @return 权限分页响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @GetMapping("/permissions")
    public ApiResponse<PageResponse<PermissionResponse>> permissions(
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(MAX_PAGE_SIZE) int pageSize) {
        return ApiResponse.success(queryService.findPermissions(page, pageSize));
    }

    /**
     * 查询角色已绑定的权限主键。
     *
     * @param roleId 角色主键
     * @return 角色权限响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @GetMapping("/roles/{roleId}/permissions")
    public ApiResponse<RolePermissionResponse> rolePermissions(@PathVariable UUID roleId) {
        return ApiResponse.success(queryService.findRolePermissions(roleId));
    }
}
