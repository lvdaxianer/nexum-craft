package com.nexumcraft.platform.skill.repository;

import java.util.UUID;

import com.nexumcraft.platform.skill.domain.SkillResourceVersion;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import com.nexumcraft.platform.skill.domain.SkillPublicationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

/**
 * Skill 不可变版本持久化端口。
 */
public interface SkillResourceVersionRepository extends JpaRepository<SkillResourceVersion, UUID> {
    /**
     * 按逻辑资源和版本查询。
     *
     * @param resourceId 逻辑资源 ID
     * @param version 版本号
     * @return 版本
     */
    Optional<SkillResourceVersion> findBySkillResourceIdAndVersion(UUID resourceId, long version);

    /** 批量读取多个 Skill 的不可变版本。 */
    List<SkillResourceVersion> findBySkillResourceIdIn(Collection<UUID> resourceIds);

    /**
     * 锁定指定版本，供审核或切换使用。
     *
     * @param resourceId 逻辑资源 ID
     * @param version 版本号
     * @return 版本
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select version from SkillResourceVersion version
            where version.skillResource.id = :resourceId
              and version.version = :version
            """)
    Optional<SkillResourceVersion> findBySkillResourceIdAndVersionForUpdate(
            UUID resourceId, long version);

    /**
     * 获取逻辑资源的最大版本号。
     *
     * @param resourceId 逻辑资源 ID
     * @return 最大版本号，无版本时返回 0
     */
    @Query("select coalesce(max(version.version), 0) from SkillResourceVersion version "
            + "where version.skillResource.id = :resourceId")
    long findMaxVersionBySkillResourceId(UUID resourceId);

    /**
     * 按版本号倒序读取版本历史。
     *
     * @param resourceId 逻辑资源 ID
     * @return 版本历史
     */
    List<SkillResourceVersion> findBySkillResourceIdOrderByVersionDesc(UUID resourceId);

    /**
     * 按平台查询已审核逻辑 Skill 的当前版本。
     *
     * @param platformId 平台标识
     * @param reviewStatuses 审核状态
     * @param keyword 名称关键字
     * @param pageable 分页参数
     * @return 当前版本分页
     */
    @Query("""
            select version from SkillResourceVersion version
            where version.platformId = :platformId
              and version.skillResource.deleted = false
              and version.skillResource.ownerId is null
              and version.reviewStatus in :reviewStatuses
              and version.version = version.skillResource.version
              and (:keyword = '' or lower(version.skillResource.name) like concat('%', :keyword, '%'))
            order by version.id desc
            """)
    Page<SkillResourceVersion> searchCurrent(String platformId,
                                             java.util.Collection<SkillReviewStatus> reviewStatuses,
                                             String keyword, Pageable pageable);

    /**
     * 查询可绑定到项目或场景模板的当前 Skill 版本。
     *
     * @param platformId 平台标识
     * @param reviewStatus 资源与版本审核状态
     * @param publicationStatus 资源发布状态
     * @return 可用 Skill 当前版本
     */
    @Query("""
            select version from SkillResourceVersion version
            where version.platformId = :platformId
              and version.skillResource.deleted = false
              and version.skillResource.ownerId is null
              and version.skillResource.reviewStatus = :reviewStatus
              and version.skillResource.publicationStatus = :publicationStatus
              and version.skillResource.enabled = true
              and version.reviewStatus = :reviewStatus
              and version.version = version.skillResource.version
            order by version.id desc
            """)
    List<SkillResourceVersion> findAvailableCurrent(String platformId,
                                                    SkillReviewStatus reviewStatus,
                                                    SkillPublicationStatus publicationStatus);

    /**
     * 按平台查询每个逻辑 Skill 最新的待审核版本。
     *
     * @param platformId 平台标识
     * @param reviewStatus 待审核状态
     * @param keyword 名称关键字
     * @param pageable 分页参数
     * @return 最新待审核版本分页
     */
    @Query("""
            select version from SkillResourceVersion version
            where version.platformId = :platformId
              and version.skillResource.deleted = false
              and version.skillResource.ownerId is null
              and version.reviewStatus = :reviewStatus
              and version.version = (
                  select max(candidate.version)
                  from SkillResourceVersion candidate
                  where candidate.skillResource.id = version.skillResource.id
                    and candidate.reviewStatus = :reviewStatus
              )
              and (:keyword = '' or lower(version.skillResource.name) like concat('%', :keyword, '%'))
            order by version.id desc
            """)
    Page<SkillResourceVersion> searchLatestPending(String platformId, SkillReviewStatus reviewStatus,
                                                   String keyword, Pageable pageable);

    /**
     * 分页查询逻辑 Skill 的版本历史。
     *
     * @param resourceId 逻辑资源 ID
     * @param pageable 分页参数
     * @return 版本分页
     */
    Page<SkillResourceVersion> findBySkillResourceId(UUID resourceId, Pageable pageable);

    /**
     * 检查同一逻辑资源是否已有相同摘要。
     *
     * @param resourceId 逻辑资源 ID
     * @param sha256 文件摘要
     * @return 是否重复
     */
    boolean existsBySkillResourceIdAndSha256(UUID resourceId, String sha256);
}
