package com.nexumcraft.platform.workspace.repository;

import java.util.UUID;

import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;

/** 工作区持久化接口。 */
public interface WorkspaceRepository extends JpaRepository<WorkspaceConfiguration, UUID> {
    Page<WorkspaceConfiguration> findByPlatformId(String platformId, Pageable pageable);

    Page<WorkspaceConfiguration> findByPlatformIdAndProjectId(
            String platformId, UUID projectId, Pageable pageable);

    @Query("select workspace from WorkspaceConfiguration workspace "
            + "join ProjectConfiguration project on project.id = workspace.projectId "
            + "where workspace.platformId = :platformId and project.ownerId = :ownerId "
            + "order by workspace.id desc")
    Page<WorkspaceConfiguration> findPageByPlatformIdAndProjectOwnerId(
            @Param("platformId") String platformId,
            @Param("ownerId") UUID ownerId,
            Pageable pageable);

    @Query("select workspace from WorkspaceConfiguration workspace "
            + "join ProjectConfiguration project on project.id = workspace.projectId "
            + "where workspace.platformId = :platformId and workspace.projectId = :projectId "
            + "and project.ownerId = :ownerId order by workspace.id desc")
    Page<WorkspaceConfiguration> findPageByPlatformIdAndProjectIdAndProjectOwnerId(
            @Param("platformId") String platformId,
            @Param("projectId") UUID projectId,
            @Param("ownerId") UUID ownerId,
            Pageable pageable);

    List<WorkspaceConfiguration> findByPlatformIdOrderByIdDesc(String platformId);

    Page<WorkspaceConfiguration> findByPlatformIdOrderByIdDesc(
            String platformId, Pageable pageable);

    long countByPlatformId(String platformId);

    List<WorkspaceConfiguration> findByPlatformIdAndProjectIdOrderByIdDesc(
            String platformId, UUID projectId);

    @Query("select workspace from WorkspaceConfiguration workspace "
            + "join ProjectConfiguration project on project.id = workspace.projectId "
            + "where workspace.platformId = :platformId and project.ownerId = :ownerId "
            + "order by workspace.id desc")
    List<WorkspaceConfiguration> findByPlatformIdAndProjectOwnerIdOrderByIdDesc(
            @Param("platformId") String platformId, @Param("ownerId") UUID ownerId);

    @Query("select count(workspace) from WorkspaceConfiguration workspace "
            + "join ProjectConfiguration project on project.id = workspace.projectId "
            + "where workspace.platformId = :platformId and project.platformId = :platformId "
            + "and project.ownerId = :ownerId")
    long countByPlatformIdAndProjectOwnerId(
            @Param("platformId") String platformId, @Param("ownerId") UUID ownerId);

    @Query("select workspace from WorkspaceConfiguration workspace "
            + "join ProjectConfiguration project on project.id = workspace.projectId "
            + "where workspace.platformId = :platformId and workspace.projectId = :projectId "
            + "and project.ownerId = :ownerId order by workspace.id desc")
    List<WorkspaceConfiguration> findByPlatformIdAndProjectIdAndProjectOwnerIdOrderByIdDesc(
            @Param("platformId") String platformId,
            @Param("projectId") UUID projectId,
            @Param("ownerId") UUID ownerId);

    List<WorkspaceConfiguration> findByPlatformIdAndProjectId(String platformId, UUID projectId);

    @Query("""
            select new com.nexumcraft.platform.workspace.repository.ProjectWorkspaceCount(
                workspace.projectId, count(workspace))
            from WorkspaceConfiguration workspace
            where workspace.platformId = :platformId
              and workspace.projectId in :projectIds
            group by workspace.projectId
            """)
    List<ProjectWorkspaceCount> countByPlatformIdAndProjectIdInGroupByProjectId(
            @Param("platformId") String platformId, @Param("projectIds") List<UUID> projectIds);

    Optional<WorkspaceConfiguration> findByPlatformIdAndId(String platformId, UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from WorkspaceConfiguration w where w.platformId = :platformId and w.id = :id")
    Optional<WorkspaceConfiguration> findByPlatformIdAndIdForUpdate(String platformId, UUID id);

    /**
     * 锁定项目下工作区以串行化名称冲突检查。
     *
     * @param platformId 平台标识
     * @param projectId 项目标识
     * @return 项目下的工作区
     * @author lvdaxianer@yeah.net
     * @date 2026-12-14
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from WorkspaceConfiguration w where w.platformId = :platformId and w.projectId = :projectId")
    List<WorkspaceConfiguration> findByPlatformIdAndProjectIdForUpdate(
            String platformId, UUID projectId);

    boolean existsByPlatformIdAndProjectIdAndNameIgnoreCase(String platformId, UUID projectId, String name);

    /**
     * 检查项目内除指定工作区外是否存在同名工作区。
     *
     * @param platformId 平台标识
     * @param projectId 项目标识
     * @param name 待检查名称
     * @param id 要排除的工作区标识
     * @return 存在同名工作区时返回 true
     * @author lvdaxianer@yeah.net
     * @date 2026-12-14
     */
    boolean existsByPlatformIdAndProjectIdAndNameIgnoreCaseAndIdNot(
            String platformId, UUID projectId, String name, UUID id);
}
