package com.nexumcraft.platform.organization.domain;

import java.util.UUID;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * 角色与权限的平台范围关联。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Entity
@Table(name = "role_permissions")
public class RolePermission extends BasePlatformEntity {
    @Column(name = "role_id", nullable = false)
    private UUID roleId;

    @Column(name = "permission_id", nullable = false)
    private UUID permissionId;

    /**
     * 提供给 JPA 的无参构造函数。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    protected RolePermission() {
    }

    /**
     * 创建角色权限关联。
     *
     * @param platformId 平台标识
     * @param roleId 角色主键
     * @param permissionId 权限主键
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public RolePermission(String platformId, UUID roleId, UUID permissionId) {
        super(platformId);
        this.roleId = roleId;
        this.permissionId = permissionId;
    }

    /**
     * 返回角色主键。
     *
     * @return 角色主键
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public UUID getRoleId() {
        return roleId;
    }

    /**
     * 返回权限主键。
     *
     * @return 权限主键
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public UUID getPermissionId() {
        return permissionId;
    }
}
