package com.nexumcraft.platform.organization.repository;

import java.util.UUID;

import com.nexumcraft.platform.organization.domain.Permission;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 权限数据访问接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public interface PermissionRepository extends JpaRepository<Permission, UUID> {
    /**
     * 按平台和编码查询权限。
     *
     * @param platformId 平台标识
     * @param code 权限编码
     * @return 权限结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    Optional<Permission> findByPlatformIdAndCode(String platformId, String code);

    /**
     * 查询平台范围内的权限。
     *
     * @param platformId 平台标识
     * @return 平台权限
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    List<Permission> findByPlatformIdOrderByIdAsc(String platformId);

    /**
     * 按平台范围批量查询权限。
     *
     * @param platformId 平台标识
     * @param ids 权限主键集合
     * @return 平台权限
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    List<Permission> findByPlatformIdAndIdIn(String platformId, Collection<UUID> ids);

    /**
     * 分页查询平台权限。
     *
     * @param platformId 平台标识
     * @param pageable 有界分页参数
     * @return 权限分页
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    Page<Permission> findByPlatformIdOrderByIdAsc(String platformId, Pageable pageable);
}
