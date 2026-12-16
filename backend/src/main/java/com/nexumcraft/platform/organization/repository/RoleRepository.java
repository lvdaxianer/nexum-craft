package com.nexumcraft.platform.organization.repository;

import java.util.UUID;

import com.nexumcraft.platform.organization.domain.Role;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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
    @Query("select r from Role r where r.platformId = :platformId "
            + "and r.code = :code and r.deleted = false")
    Optional<Role> findByPlatformIdAndCode(
            @Param("platformId") String platformId, @Param("code") String code);

    /**
     * 查询平台范围内的角色。
     *
     * @param platformId 平台标识
     * @return 平台角色
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Query("select r from Role r where r.platformId = :platformId "
            + "and r.deleted = false order by r.id asc")
    List<Role> findByPlatformIdOrderByIdAsc(@Param("platformId") String platformId);

    /**
     * 按平台范围批量查询角色。
     *
     * @param platformId 平台标识
     * @param ids 角色主键集合
     * @return 平台角色
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Query("select r from Role r where r.platformId = :platformId "
            + "and r.id in :ids and r.deleted = false")
    List<Role> findByPlatformIdAndIdIn(
            @Param("platformId") String platformId, @Param("ids") Collection<UUID> ids);

    /**
     * 分页查询平台角色。
     *
     * @param platformId 平台标识
     * @param pageable 有界分页参数
     * @return 角色分页
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Query(value = "select r from Role r where r.platformId = :platformId "
            + "and r.deleted = false order by r.id asc",
            countQuery = "select count(r) from Role r where r.platformId = :platformId "
                    + "and r.deleted = false")
    Page<Role> findByPlatformIdOrderByIdAsc(
            @Param("platformId") String platformId, Pageable pageable);
}
