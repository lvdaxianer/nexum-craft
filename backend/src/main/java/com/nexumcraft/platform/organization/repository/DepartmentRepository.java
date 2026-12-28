package com.nexumcraft.platform.organization.repository;

import java.util.UUID;

import com.nexumcraft.platform.organization.domain.Department;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * 部门数据访问接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public interface DepartmentRepository extends JpaRepository<Department, UUID> {
    /**
     * 查询平台下的直属部门并按稳定顺序返回。
     *
     * @param platformId 平台标识
     * @param parentId 父部门主键
     * @return 直属部门
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Query("select d from Department d where d.platformId = :platformId "
            + "and d.parentId = :parentId and d.deleted = false "
            + "order by d.sortOrder asc, d.id asc")
    List<Department> findByPlatformIdAndParentIdOrderBySortOrderAscIdAsc(
            @Param("platformId") String platformId, @Param("parentId") UUID parentId);

    /** 按当前分页部门主键批量查询直属子部门。 */
    @Query("select d from Department d where d.platformId = :platformId "
            + "and d.parentId in :parentIds and d.deleted = false "
            + "order by d.parentId asc, d.sortOrder asc, d.id asc")
    List<Department> findByPlatformIdAndParentIdInOrderByParentIdAscSortOrderAscIdAsc(
            @Param("platformId") String platformId, @Param("parentIds") Collection<UUID> parentIds);

    /**
     * 按平台和部门主键查询部门。
     *
     * @param platformId 平台标识
     * @param id 部门主键
     * @return 部门结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Query("select d from Department d where d.platformId = :platformId "
            + "and d.id = :id and d.deleted = false")
    Optional<Department> findByPlatformIdAndId(
            @Param("platformId") String platformId, @Param("id") UUID id);

    /** 按平台查询未删除同名部门。 */
    @Query("select d from Department d where d.platformId = :platformId "
            + "and d.name = :name and d.deleted = false")
    List<Department> findByPlatformIdAndName(
            @Param("platformId") String platformId, @Param("name") String name);

    /** 判断平台是否存在指定父部门下的活跃子部门。 */
    @Query("select count(d) > 0 from Department d where d.platformId = :platformId "
            + "and d.parentId = :parentId and d.deleted = false")
    boolean existsByPlatformIdAndParentIdAndDeletedFalse(
            @Param("platformId") String platformId, @Param("parentId") UUID parentId);

    /**
     * 查询平台全部部门，供构造层级关系和后代范围使用。
     *
     * @param platformId 平台标识
     * @return 稳定顺序部门列表
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Query("select d from Department d where d.platformId = :platformId "
            + "and d.deleted = false order by d.sortOrder asc, d.id asc")
    List<Department> findByPlatformIdOrderBySortOrderAscIdAsc(
            @Param("platformId") String platformId);

    /**
     * 分页查询平台部门。
     *
     * @param platformId 平台标识
     * @param pageable 有界分页参数
     * @return 部门分页
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Query(value = "select d from Department d where d.platformId = :platformId "
            + "and d.deleted = false order by d.sortOrder asc, d.id asc",
            countQuery = "select count(d) from Department d where d.platformId = :platformId "
                    + "and d.deleted = false")
    Page<Department> findByPlatformIdOrderBySortOrderAscIdAsc(
            @Param("platformId") String platformId, Pageable pageable);

    /**
     * 按平台批量查询部门，防止跨平台主键被解析。
     *
     * @param platformId 平台标识
     * @param ids 部门主键集合
     * @return 平台部门
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Query("select d from Department d where d.platformId = :platformId "
            + "and d.id in :ids and d.deleted = false")
    List<Department> findByPlatformIdAndIdIn(
            @Param("platformId") String platformId, @Param("ids") Collection<UUID> ids);
}
