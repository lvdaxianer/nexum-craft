package com.nexumcraft.platform.organization.repository;

import java.util.UUID;

import com.nexumcraft.platform.organization.domain.Department;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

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
    List<Department> findByPlatformIdAndParentIdOrderBySortOrderAscIdAsc(
            String platformId, UUID parentId);

    /**
     * 按平台和部门主键查询部门。
     *
     * @param platformId 平台标识
     * @param id 部门主键
     * @return 部门结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    Optional<Department> findByPlatformIdAndId(String platformId, UUID id);

    /**
     * 查询平台全部部门，供构造层级关系和后代范围使用。
     *
     * @param platformId 平台标识
     * @return 稳定顺序部门列表
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    List<Department> findByPlatformIdOrderBySortOrderAscIdAsc(String platformId);

    /**
     * 分页查询平台部门。
     *
     * @param platformId 平台标识
     * @param pageable 有界分页参数
     * @return 部门分页
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    Page<Department> findByPlatformIdOrderBySortOrderAscIdAsc(
            String platformId, Pageable pageable);

    /**
     * 按平台批量查询部门，防止跨平台主键被解析。
     *
     * @param platformId 平台标识
     * @param ids 部门主键集合
     * @return 平台部门
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    List<Department> findByPlatformIdAndIdIn(String platformId, Collection<UUID> ids);
}
