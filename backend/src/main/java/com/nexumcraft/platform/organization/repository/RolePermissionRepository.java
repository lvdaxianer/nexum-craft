package com.nexumcraft.platform.organization.repository;

import java.util.UUID;

import com.nexumcraft.platform.organization.domain.RolePermission;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * 角色权限关联数据访问接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public interface RolePermissionRepository extends JpaRepository<RolePermission, UUID> {
    /**
     * 查询平台范围内角色的全部权限关联。
     *
     * @param platformId 平台标识
     * @param roleId 角色主键
     * @return 角色权限关联
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    List<RolePermission> findByPlatformIdAndRoleId(String platformId, UUID roleId);

    /**
     * 按平台范围批量查询角色权限关系。
     *
     * @param platformId 平台标识
     * @param roleIds 角色主键集合
     * @return 角色权限关系
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    List<RolePermission> findByPlatformIdAndRoleIdIn(String platformId, Collection<UUID> roleIds);

    /**
     * 删除平台范围内角色的全部权限关系。
     *
     * @param platformId 平台标识
     * @param roleId 角色主键
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    void deleteByPlatformIdAndRoleId(String platformId, UUID roleId);

    /** 批量统计平台角色权限数量。 */
    @Query("select r.roleId as roleId, count(r.id) as permissionCount "
            + "from RolePermission r where r.platformId = :platformId "
            + "and r.roleId in :roleIds group by r.roleId")
    List<RolePermissionCount> countByPlatformIdAndRoleIdIn(
            @Param("platformId") String platformId, @Param("roleIds") Collection<UUID> roleIds);

    /** 角色权限聚合结果。 */
    interface RolePermissionCount {
        UUID getRoleId();

        long getPermissionCount();
    }
}
