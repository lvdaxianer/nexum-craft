package com.nexumcraft.platform.skill.repository;

import java.util.UUID;

import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

/**
 * Skill 资源持久化端口，具体 Spring Data 实现由持久化任务补齐。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public interface SkillResourceRepository extends JpaRepository<SkillResource, UUID> {
    /**
     * 分页查询平台内未删除的审核状态资源。
     *
     * @param platformId 平台标识
     * @param reviewStatuses 审核状态集合
     * @param pageable 分页参数
     * @return 资源分页
     */
    @Query("""
            select skill from SkillResource skill
            where skill.platformId = :platformId
              and skill.deleted = false
              and skill.reviewStatus in :reviewStatuses
              and (:keyword = '' or lower(skill.name) like concat('%', :keyword, '%'))
            order by skill.id desc
            """)
    Page<SkillResource> search(String platformId, Collection<SkillReviewStatus> reviewStatuses,
                               String keyword, Pageable pageable);

    /**
     * 按平台和主键查询未删除资源。
     *
     * @param platformId 平台标识
     * @param id 资源主键
     * @return 资源
     */
    Optional<SkillResource> findByPlatformIdAndIdAndDeletedFalse(String platformId, UUID id);

    /** 按用户读取未删除的个人 Skill。 */
    List<SkillResource> findByPlatformIdAndOwnerIdAndDeletedFalse(String platformId, UUID ownerId);

    /** 批量读取平台内未删除 Skill 资源。 */
    List<SkillResource> findByPlatformIdAndIdInAndDeletedFalse(String platformId, Collection<UUID> ids);

    /**
     * 按平台和规范化名称锁定公共 Skill。
     *
     * @param platformId 平台标识
     * @param normalizedName 规范化名称
     * @return 公共 Skill
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select skill from SkillResource skill
            where skill.platformId = :platformId
              and skill.ownerId is null
              and skill.normalizedName = :normalizedName
              and skill.deleted = false
            """)
    Optional<SkillResource> findByPlatformIdAndNormalizedNameForUpdate(
            String platformId, String normalizedName);

    /** 按平台、个人所有者和规范化名称锁定个人 Skill。 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select skill from SkillResource skill
            where skill.platformId = :platformId
              and skill.ownerId = :ownerId
              and skill.normalizedName = :normalizedName
              and skill.deleted = false
            """)
    Optional<SkillResource> findByPlatformIdAndOwnerIdAndNormalizedNameForUpdate(
            String platformId, UUID ownerId, String normalizedName);

    /**
     * 按平台和主键锁定查询资源。
     *
     * @param platformId 平台标识
     * @param id 资源主键
     * @return 资源
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select skill from SkillResource skill
            where skill.platformId = :platformId
              and skill.id = :id
              and skill.deleted = false
            """)
    Optional<SkillResource> findByPlatformIdAndIdForUpdate(String platformId, UUID id);

    /**
     * 保存并立即刷新资源。
     *
     * @param resource 资源
     * @return 保存后的资源
     */
}
