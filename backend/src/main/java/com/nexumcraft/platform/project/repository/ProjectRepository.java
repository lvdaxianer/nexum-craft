package com.nexumcraft.platform.project.repository;

import java.util.UUID;

import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.web.ProjectOptionResponse;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;

/**
 * 项目配置数据访问接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public interface ProjectRepository extends JpaRepository<ProjectConfiguration, UUID> {
    @Query("""
            select project from ProjectConfiguration project
            where project.platformId = :platformId
              and project.deleted = false
              and project.archived = :archived
              and (:keyword = '' or lower(project.name) like concat('%', :keyword, '%'))
            order by project.id desc
            """)
    Page<ProjectConfiguration> findPageByPlatformIdAndArchived(
            @Param("platformId") String platformId,
            @Param("archived") boolean archived,
            @Param("keyword") String keyword,
            Pageable pageable);

    @Query("""
            select project from ProjectConfiguration project
            where project.platformId = :platformId
              and project.ownerId = :ownerId
              and project.deleted = false
              and project.archived = :archived
              and (:keyword = '' or lower(project.name) like concat('%', :keyword, '%'))
            order by project.id desc
            """)
    Page<ProjectConfiguration> findPageByPlatformIdAndOwnerIdAndArchived(
            @Param("platformId") String platformId,
            @Param("ownerId") UUID ownerId,
            @Param("archived") boolean archived,
            @Param("keyword") String keyword,
            Pageable pageable);

    List<ProjectConfiguration> findByPlatformIdAndDeletedFalseOrderByIdDesc(String platformId);

    List<ProjectConfiguration> findByPlatformIdAndOwnerIdAndDeletedFalseOrderByIdDesc(
            String platformId, UUID ownerId);

    Page<ProjectConfiguration> findByPlatformIdAndDeletedFalseOrderByIdDesc(
            String platformId, Pageable pageable);

    Page<ProjectConfiguration> findByPlatformIdAndOwnerIdAndDeletedFalseOrderByIdDesc(
            String platformId, UUID ownerId, Pageable pageable);

    long countByPlatformIdAndDeletedFalse(String platformId);

    long countByPlatformIdAndOwnerIdAndDeletedFalse(String platformId, UUID ownerId);

    @Query("select new com.nexumcraft.platform.project.web.ProjectOptionResponse("
            + "project.id, project.name, project.archived) from ProjectConfiguration project "
            + "where project.platformId = :platformId and project.deleted = false order by project.id desc")
    List<ProjectOptionResponse> findOptionsByPlatformIdAndDeletedFalse(
            @Param("platformId") String platformId);

    @Query("select new com.nexumcraft.platform.project.web.ProjectOptionResponse("
            + "project.id, project.name, project.archived) from ProjectConfiguration project "
            + "where project.platformId = :platformId and project.ownerId = :ownerId "
            + "and project.deleted = false order by project.id desc")
    List<ProjectOptionResponse> findOptionsByPlatformIdAndOwnerIdAndDeletedFalse(
            @Param("platformId") String platformId, @Param("ownerId") UUID ownerId);

    Optional<ProjectConfiguration> findByPlatformIdAndIdAndDeletedFalse(String platformId, UUID id);

    Optional<ProjectConfiguration> findByPlatformIdAndOwnerIdAndIdAndDeletedFalse(
            String platformId, UUID ownerId, UUID id);

    List<ProjectConfiguration> findByPlatformIdAndIdInAndDeletedFalse(String platformId, List<UUID> ids);

    Optional<ProjectConfiguration> findByPlatformIdAndNameIgnoreCaseAndDeletedFalse(
            String platformId, String name);

    @Query("""
            select new com.nexumcraft.platform.project.repository.ProjectArchiveCount(
                project.archived, count(project))
            from ProjectConfiguration project
            where project.platformId = :platformId
              and project.deleted = false
              and (:ownerId is null or project.ownerId = :ownerId)
            group by project.archived
            """)
    List<ProjectArchiveCount> countByPlatformIdAndOptionalOwnerGroupedByArchived(
            @Param("platformId") String platformId, @Param("ownerId") UUID ownerId);

    @Query("""
            select case when count(project) > 0 then true else false end
            from ProjectConfiguration project
            where project.platformId = :platformId
              and project.deleted = false
              and (project.textModelId = :modelId or project.multimodalModelId = :modelId)
            """)
    boolean existsByPlatformIdAndModelId(String platformId, UUID modelId);

    /**
     * 为历史项目补齐内置平台管理员所有者，重复执行保持幂等。
     *
     * @param platformId 平台标识
     * @param ownerId 内置管理员用户标识
     * @return 被补齐的项目数量
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @Modifying
    @Query("update ProjectConfiguration project set project.ownerId = :ownerId "
            + "where project.platformId = :platformId and project.ownerId is null")
    int claimUnownedByPlatformId(
            @Param("platformId") String platformId, @Param("ownerId") UUID ownerId);
}
