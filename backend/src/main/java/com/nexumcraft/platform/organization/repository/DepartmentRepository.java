package com.nexumcraft.platform.organization.repository;

import com.nexumcraft.platform.organization.domain.Department;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 部门数据访问接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public interface DepartmentRepository extends JpaRepository<Department, Long> {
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
            String platformId, Long parentId);

    /**
     * 按平台和部门主键查询部门。
     *
     * @param platformId 平台标识
     * @param id 部门主键
     * @return 部门结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    Optional<Department> findByPlatformIdAndId(String platformId, Long id);
}
