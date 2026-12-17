package com.nexumcraft.platform.organization.repository;

import java.util.UUID;

import com.nexumcraft.platform.organization.domain.UserRole;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * 用户角色关联数据访问接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public interface UserRoleRepository extends JpaRepository<UserRole, UUID> {
    /**
     * 查询平台范围内用户的全部角色关联。
     *
     * @param platformId 平台标识
     * @param userId 用户主键
     * @return 用户角色关联
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    List<UserRole> findByPlatformIdAndUserId(String platformId, UUID userId);

    /**
     * 删除用户的全部角色关系，用户逻辑删除时使用。
     *
     * @param platformId 平台标识
     * @param userId 用户主键
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    void deleteByPlatformIdAndUserId(String platformId, UUID userId);

    /**
     * 批量查询平台用户角色关系。
     *
     * @param platformId 平台标识
     * @param userIds 用户主键集合
     * @return 用户角色关系
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    List<UserRole> findByPlatformIdAndUserIdIn(String platformId, Collection<UUID> userIds);

    /**
     * 判断平台范围内用户角色关联是否已经存在。
     *
     * @param platformId 平台标识
     * @param userId 用户主键
     * @param roleId 角色主键
     * @return 是否存在
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    boolean existsByPlatformIdAndUserIdAndRoleId(String platformId, UUID userId, UUID roleId);

    /**
     * 统计平台角色的成员关系数量。
     *
     * @param platformId 平台标识
     * @param roleId 角色主键
     * @return 成员数量
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    long countByPlatformIdAndRoleId(String platformId, UUID roleId);

    /**
     * 批量统计平台角色成员数量。
     *
     * @param platformId 平台标识
     * @param roleIds 角色主键集合
     * @return 角色成员计数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @Query("select r.roleId as roleId, count(r.id) as memberCount "
            + "from UserRole r where r.platformId = :platformId "
            + "and r.roleId in :roleIds group by r.roleId")
    List<RoleMemberCount> countMembersByPlatformIdAndRoleIdIn(
            @Param("platformId") String platformId, @Param("roleIds") Collection<UUID> roleIds);

    /**
     * 角色成员聚合结果。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    interface RoleMemberCount {
        UUID getRoleId();

        long getMemberCount();
    }
}
