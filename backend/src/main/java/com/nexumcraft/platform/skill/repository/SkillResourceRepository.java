package com.nexumcraft.platform.skill.repository;

import com.nexumcraft.platform.skill.domain.SkillResource;
import java.util.Optional;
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
public interface SkillResourceRepository extends JpaRepository<SkillResource, Long> {
    /**
     * 按平台和规范化名称锁定查询资源。
     *
     * @param platformId 平台标识
     * @param normalizedName 规范化名称
     * @return 资源
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select skill from SkillResource skill
            where skill.platformId = :platformId
              and skill.normalizedName = :normalizedName
              and skill.deleted = false
            """)
    Optional<SkillResource> findByPlatformIdAndNormalizedNameForUpdate(
            String platformId, String normalizedName);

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
    Optional<SkillResource> findByPlatformIdAndIdForUpdate(String platformId, Long id);

    /**
     * 保存并立即刷新资源。
     *
     * @param resource 资源
     * @return 保存后的资源
     */
}
