package com.nexumcraft.platform.project.material.repository;

import com.nexumcraft.platform.project.material.domain.ProjectMaterial;
import com.nexumcraft.platform.project.material.domain.ProjectMaterialStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** 项目资料持久化端口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-24
 */
public interface ProjectMaterialRepository extends JpaRepository<ProjectMaterial, UUID>,
        JpaSpecificationExecutor<ProjectMaterial> {
    /** 按项目、状态和关键字分页查询资料。 */
    @Query("""
            select material from ProjectMaterial material
            where material.platformId = :platformId
              and material.projectId = :projectId
              and (:status is null or material.status = :status)
              and (:keyword = '' or lower(concat(material.title, ' ', material.content, ' ',
                  coalesce(material.groupName, ''), ' ', material.tagsJson)) like concat('%', :keyword, '%'))
            """)
    Page<ProjectMaterial> search(String platformId, UUID projectId, ProjectMaterialStatus status,
                                 String keyword, Pageable pageable);

    /** 按项目、状态、关键字、精确分组和资料类型分页查询。 */
    @Query("""
            select material from ProjectMaterial material
            where material.platformId = :platformId
              and material.projectId = :projectId
              and (:status is null or material.status = :status)
              and (:keyword = '' or lower(concat(material.title, ' ', material.content, ' ',
                  coalesce(material.groupName, ''), ' ', material.tagsJson)) like concat('%', :keyword, '%'))
              and (:groupName is null or material.groupName = :groupName)
              and (
                  :kind = ''
                  or (:kind = 'markdown' and (
                      material.originalFilename is null
                      or (lower(coalesce(material.contentType, '')) like 'text/%' and lower(coalesce(material.originalFilename, '')) not like '%.csv')
                      or lower(coalesce(material.contentType, '')) like '%markdown%'
                      or lower(coalesce(material.originalFilename, '')) like '%.md'
                      or lower(coalesce(material.originalFilename, '')) like '%.markdown'
                      or lower(coalesce(material.originalFilename, '')) like '%.txt'))
                  or (:kind = 'pdf' and (
                      lower(coalesce(material.contentType, '')) like '%pdf%'
                      or lower(coalesce(material.originalFilename, '')) like '%.pdf'))
                  or (:kind = 'word' and (
                      lower(coalesce(material.contentType, '')) like '%word%'
                      or lower(coalesce(material.originalFilename, '')) like '%.doc'
                      or lower(coalesce(material.originalFilename, '')) like '%.docx'))
                  or (:kind = 'excel' and (
                      lower(coalesce(material.contentType, '')) like '%excel%'
                      or lower(coalesce(material.contentType, '')) like '%spreadsheet%'
                      or lower(coalesce(material.originalFilename, '')) like '%.xls'
                      or lower(coalesce(material.originalFilename, '')) like '%.xlsx'
                      or lower(coalesce(material.originalFilename, '')) like '%.csv'))
                  or (:kind = 'image' and lower(coalesce(material.contentType, '')) like 'image/%')
              )
            """)
    Page<ProjectMaterial> searchFiltered(@Param("platformId") String platformId,
                                         @Param("projectId") UUID projectId,
                                         @Param("status") ProjectMaterialStatus status,
                                         @Param("keyword") String keyword,
                                         @Param("groupName") String groupName,
                                         @Param("kind") String kind,
                                         Pageable pageable);

    /** 按项目和资料 ID 查找资料。 */
    Optional<ProjectMaterial> findByPlatformIdAndProjectIdAndId(
            String platformId, UUID projectId, UUID id);

    /** 查询分组内是否存在同名资料。 */
    @Query("""
            select case when count(material) > 0 then true else false end
            from ProjectMaterial material
            where material.platformId = :platformId
              and material.projectId = :projectId
              and lower(material.title) = lower(:title)
              and ((material.groupName = :groupName) or (material.groupName is null and :groupName is null))
              and (:excludedId is null or material.id <> :excludedId)
            """)
    boolean existsTitleConflict(String platformId, UUID projectId, String groupName,
                                String title, UUID excludedId);
}
