package com.nexumcraft.platform.auth.repository;

import java.util.UUID;

import com.nexumcraft.platform.auth.domain.PlatformUser;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * 平台用户数据访问接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public interface PlatformUserRepository extends JpaRepository<PlatformUser, UUID> {
    /**
     * 按平台和登录名查询用户，避免跨平台命中同名账号。
     *
     * @param platformId 平台标识
     * @param username 登录名
     * @return 用户结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Query("select u from PlatformUser u where u.platformId = :platformId "
            + "and u.username = :username and u.deleted = false")
    Optional<PlatformUser> findByPlatformIdAndUsername(
            @Param("platformId") String platformId, @Param("username") String username);

    /**
     * 判断平台内登录名是否曾被使用，包含逻辑删除用户。
     *
     * @param platformId 平台标识
     * @param username 登录名
     * @return 是否已经占用
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    boolean existsByPlatformIdAndUsername(String platformId, String username);

    /**
     * 按平台和用户主键查询用户，防止跨平台主键引用被错误解析。
     *
     * @param platformId 平台标识
     * @param id 用户主键
     * @return 用户结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Query("select u from PlatformUser u where u.platformId = :platformId "
            + "and u.id = :id and u.deleted = false")
    Optional<PlatformUser> findByPlatformIdAndId(
            @Param("platformId") String platformId, @Param("id") UUID id);

    /** 在个人 Skill 变更或同步确认的短事务内锁定用户记录。 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from PlatformUser u where u.platformId = :platformId "
            + "and u.id = :id and u.deleted = false")
    Optional<PlatformUser> findByPlatformIdAndIdForUpdate(
            @Param("platformId") String platformId, @Param("id") UUID id);

    /**
     * 按平台分页查询用户。
     *
     * @param platformId 平台标识
     * @param pageable 有界分页参数
     * @return 用户分页
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Query(value = "select u from PlatformUser u where u.platformId = :platformId "
            + "and u.deleted = false order by u.id asc",
            countQuery = "select count(u) from PlatformUser u where u.platformId = :platformId "
                    + "and u.deleted = false")
    Page<PlatformUser> findByPlatformIdOrderByIdAsc(
            @Param("platformId") String platformId, Pageable pageable);

    /**
     * 按平台和部门后代范围分页查询用户。
     *
     * @param platformId 平台标识
     * @param departmentIds 部门范围
     * @param pageable 有界分页参数
     * @return 用户分页
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Query(value = "select u from PlatformUser u where u.platformId = :platformId "
            + "and u.departmentId in :departmentIds and u.deleted = false order by u.id asc",
            countQuery = "select count(u) from PlatformUser u where u.platformId = :platformId "
                    + "and u.departmentId in :departmentIds and u.deleted = false")
    Page<PlatformUser> findByPlatformIdAndDepartmentIdInOrderByIdAsc(
            @Param("platformId") String platformId,
            @Param("departmentIds") Collection<UUID> departmentIds,
            Pageable pageable);

    /**
     * 按平台批量读取用户，供审计和组织响应补齐名称。
     *
     * @param platformId 平台标识
     * @param ids 用户主键集合
     * @return 平台用户
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @Query("select u from PlatformUser u where u.platformId = :platformId "
            + "and u.id in :ids and u.deleted = false")
    List<PlatformUser> findByPlatformIdAndIdIn(
            @Param("platformId") String platformId, @Param("ids") Collection<UUID> ids);

    /** 统计平台指定部门的直接成员数量。 */
    @Query("select count(u) from PlatformUser u where u.platformId = :platformId "
            + "and u.departmentId = :departmentId and u.deleted = false")
    long countByPlatformIdAndDepartmentId(
            @Param("platformId") String platformId, @Param("departmentId") UUID departmentId);

    /**
     * 统计平台部门的直接成员数量。
     *
     * @param platformId 平台标识
     * @param departmentIds 部门主键集合
     * @return 部门成员计数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Query("select u.departmentId as departmentId, count(u.id) as memberCount "
            + "from PlatformUser u where u.platformId = :platformId "
            + "and u.departmentId in :departmentIds and u.deleted = false group by u.departmentId")
    List<DepartmentMemberCount> countMembersByPlatformIdAndDepartmentIdIn(
            @Param("platformId") String platformId,
            @Param("departmentIds") Collection<UUID> departmentIds);

    /**
     * 平台部门直接成员计数投影。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    interface DepartmentMemberCount {
        /**
         * 返回部门主键。
         *
         * @return 部门主键
         * @author lvdaxianer@yeah.net
         * @date 2026-12-02
         */
        UUID getDepartmentId();

        /**
         * 返回直接成员数量。
         *
         * @return 成员数量
         * @author lvdaxianer@yeah.net
         * @date 2026-12-02
         */
        long getMemberCount();
    }
}
