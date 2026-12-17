package com.nexumcraft.platform.organization.web;

import java.util.UUID;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiResponse;
import com.nexumcraft.platform.organization.service.OrganizationCommandService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台组织管理写接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@RestController
@Validated
@RequestMapping("/api/v1/admin")
public class OrganizationCommandController {
    private final OrganizationCommandService commandService;

    /**
     * 创建组织管理写控制器。
     *
     * @param commandService 组织管理写服务
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public OrganizationCommandController(OrganizationCommandService commandService) {
        this.commandService = commandService;
    }

    /**
     * 创建平台用户。
     *
     * @param actor 当前管理员
     * @param request 创建请求
     * @return 新用户摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @PostMapping("/users")
    public ResponseEntity<ApiResponse<UserResponse>> createUser(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody CreateUserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(commandService.createUser(actor, request)));
    }

    /**
     * 更新平台用户资料，登录名保持不变。
     *
     * @param actor 当前管理员
     * @param userId 用户主键
     * @param request 更新请求
     * @return 更新后的用户摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @PutMapping("/users/{userId}")
    public ApiResponse<UserResponse> updateUser(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID userId,
            @Valid @RequestBody UpdateUserRequest request) {
        return ApiResponse.success(commandService.updateUser(actor, userId, request));
    }

    /**
     * 逻辑删除平台用户并撤销其会话。
     *
     * @param actor 当前管理员
     * @param userId 用户主键
     * @return 空成功响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @DeleteMapping("/users/{userId}")
    public ApiResponse<Void> deleteUser(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID userId) {
        commandService.deleteUser(actor, userId);
        return ApiResponse.success(null);
    }

    /**
     * 创建部门。
     *
     * @param actor 当前管理员
     * @param request 创建请求
     * @return 新部门摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @PostMapping("/departments")
    public ResponseEntity<ApiResponse<DepartmentResponse>> createDepartment(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody CreateDepartmentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(commandService.createDepartment(actor, request)));
    }

    /**
     * 更新部门。
     *
     * @param actor 当前管理员
     * @param departmentId 部门主键
     * @param request 更新请求
     * @return 部门摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @PutMapping("/departments/{departmentId}")
    public ApiResponse<DepartmentResponse> updateDepartment(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID departmentId,
            @Valid @RequestBody UpdateDepartmentRequest request) {
        return ApiResponse.success(commandService.updateDepartment(actor, departmentId, request));
    }

    /**
     * 逻辑删除部门。
     *
     * @param actor 当前管理员
     * @param departmentId 部门主键
     * @return 空响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @DeleteMapping("/departments/{departmentId}")
    public ApiResponse<Void> deleteDepartment(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID departmentId) {
        commandService.deleteDepartment(actor, departmentId);
        return ApiResponse.success(null);
    }

    /**
     * 创建角色。
     *
     * @param actor 当前管理员
     * @param request 创建请求
     * @return 新角色摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @PostMapping("/roles")
    public ResponseEntity<ApiResponse<RoleResponse>> createRole(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody CreateRoleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(commandService.createRole(actor, request)));
    }

    /**
     * 更新角色。
     *
     * @param actor 当前管理员
     * @param roleId 角色主键
     * @param request 更新请求
     * @return 角色摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @PutMapping("/roles/{roleId}")
    public ApiResponse<RoleResponse> updateRole(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID roleId,
            @Valid @RequestBody UpdateRoleRequest request) {
        return ApiResponse.success(commandService.updateRole(actor, roleId, request));
    }

    /**
     * 逻辑删除角色。
     *
     * @param actor 当前管理员
     * @param roleId 角色主键
     * @return 空响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @DeleteMapping("/roles/{roleId}")
    public ApiResponse<Void> deleteRole(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID roleId) {
        commandService.deleteRole(actor, roleId);
        return ApiResponse.success(null);
    }

    /**
     * 变更用户启用状态。
     *
     * @param actor 当前管理员
     * @param userId 目标用户
     * @param request 状态请求
     * @return 用户摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @PatchMapping("/users/{userId}/status")
    public ApiResponse<UserResponse> changeUserStatus(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID userId,
            @Valid @RequestBody UserStatusRequest request) {
        return ApiResponse.success(commandService.changeUserStatus(actor, userId, request));
    }

    /**
     * 为用户分配角色。
     *
     * @param actor 当前管理员
     * @param userId 用户主键
     * @param roleId 角色主键
     * @return 用户摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @PutMapping("/users/{userId}/roles/{roleId}")
    public ApiResponse<UserResponse> assignUserRole(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID userId,
            @PathVariable UUID roleId) {
        return ApiResponse.success(commandService.assignUserRole(actor, userId, roleId));
    }

    /**
     * 替换角色权限集合。
     *
     * @param actor 当前管理员
     * @param roleId 角色主键
     * @param request 权限集合请求
     * @return 角色权限摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @PutMapping("/roles/{roleId}/permissions")
    public ApiResponse<RolePermissionResponse> replaceRolePermissions(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID roleId,
            @Valid @RequestBody RolePermissionUpdateRequest request) {
        return ApiResponse.success(commandService.replaceRolePermissions(actor, roleId, request));
    }
}
