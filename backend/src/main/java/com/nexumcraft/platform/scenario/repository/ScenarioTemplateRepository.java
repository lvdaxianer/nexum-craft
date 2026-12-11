package com.nexumcraft.platform.scenario.repository;

import com.nexumcraft.platform.scenario.domain.ScenarioTemplate;
import com.nexumcraft.platform.skill.domain.SkillPublicationStatus;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

/** 场景模板聚合持久化端口。 */
public interface ScenarioTemplateRepository extends JpaRepository<ScenarioTemplate, UUID> {
    /** 按平台和主键查询未删除模板。 */
    Optional<ScenarioTemplate> findByPlatformIdAndIdAndDeletedFalse(String platformId, UUID id);

    /** 锁定平台内未删除模板，供写事务校验乐观锁。 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select template from ScenarioTemplate template
            where template.platformId = :platformId
              and template.id = :id
              and template.deleted = false
            """)
    Optional<ScenarioTemplate> findByPlatformIdAndIdAndDeletedFalseForUpdate(
            String platformId, UUID id);

    /** 按名称锁定查询未删除模板。 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select template from ScenarioTemplate template
            where template.platformId = :platformId
              and template.normalizedName = :normalizedName
              and template.deleted = false
            """)
    Optional<ScenarioTemplate> findByPlatformIdAndNormalizedNameForUpdate(
            String platformId, String normalizedName);

    /** 查询平台内已公开模板。 */
    List<ScenarioTemplate> findByPlatformIdAndEnabledTrueAndPublicationStatusAndDeletedFalseOrderByIdDesc(
            String platformId, SkillPublicationStatus publicationStatus);

    /** 分页查询平台内未删除模板。 */
    Page<ScenarioTemplate> findByPlatformIdAndDeletedFalseOrderByIdDesc(
            String platformId, Pageable pageable);
}
