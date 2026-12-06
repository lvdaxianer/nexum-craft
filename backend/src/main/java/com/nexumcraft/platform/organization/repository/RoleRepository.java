package com.nexumcraft.platform.organization.repository;

import java.util.UUID;

import com.nexumcraft.platform.organization.domain.Role;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 角色数据访问接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public interface RoleRepository extends JpaRepository<Role, UUID> {
    /**
     * 按平台和编码查询角色。
     *
     * @param platformId 平台标识
     * @param code 角色编码
     * @return 角色结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    Optional<Role> findByPlatformIdAndCode(String platformId, String code);

    /**
     * 查询平台范围内的角色。
     *
     * @param platformId 平台标识
     * @return 平台角色
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    List<Role> findByPlatformIdOrderByIdAsc(String platformId);

    /**
     * 按平台范围批量查询角色。
     *
     * @param platformId 平台标识
     * @param ids 角色主键集合
     * @return 平台角色
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    List<Role> findByPlatformIdAndIdIn(String platformId, Collection<UUID> ids);

    /**
     * 分页查询平台角色。
     *
     * @param platformId 平台标识
     * @param pageable 有界分页参数
     * @return 角色分页
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    Page<Role> findByPlatformIdOrderByIdAsc(String platformId, Pageable pageable);
}
