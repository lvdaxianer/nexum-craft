package com.nexumcraft.platform.organization.domain;

import java.util.UUID;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/**
 * 用户与角色的平台范围关联。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Entity
@Table(name = "user_roles")
public class UserRole extends BasePlatformEntity {
    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Column(name = "role_id", nullable = false)
    private UUID roleId;

    /**
     * 提供给 JPA 的无参构造函数。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    protected UserRole() {
    }

    /**
     * 创建用户角色关联。
     *
     * @param platformId 平台标识
     * @param userId 用户主键
     * @param roleId 角色主键
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public UserRole(String platformId, UUID userId, UUID roleId) {
        super(platformId);
        this.userId = userId;
        this.roleId = roleId;
    }

    /**
     * 返回用户主键。
     *
     * @return 用户主键
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public UUID getUserId() {
        return userId;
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
}
