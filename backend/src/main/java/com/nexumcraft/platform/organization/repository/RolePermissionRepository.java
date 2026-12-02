package com.nexumcraft.platform.organization.repository;

import com.nexumcraft.platform.organization.domain.RolePermission;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 角色权限关联数据访问接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public interface RolePermissionRepository extends JpaRepository<RolePermission, Long> {
    /**
     * 查询平台范围内角色的全部权限关联。
     *
     * @param platformId 平台标识
     * @param roleId 角色主键
     * @return 角色权限关联
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    List<RolePermission> findByPlatformIdAndRoleId(String platformId, Long roleId);
}
