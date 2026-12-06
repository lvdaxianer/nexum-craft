package com.nexumcraft.platform.organization.repository;

import java.util.UUID;

import com.nexumcraft.platform.organization.domain.UserRole;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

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
}
