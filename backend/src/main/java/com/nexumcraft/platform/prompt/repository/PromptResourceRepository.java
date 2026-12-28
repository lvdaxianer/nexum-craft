package com.nexumcraft.platform.prompt.repository;

import com.nexumcraft.platform.prompt.domain.PromptResource;
import com.nexumcraft.platform.skill.domain.SkillPublicationStatus;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

/** Prompt 资源持久化端口。 */
public interface PromptResourceRepository extends JpaRepository<PromptResource, UUID> {
    /** 按当前模板页关联的 Prompt ID 批量读取未删除资源。 */
    List<PromptResource> findByPlatformIdAndIdInAndDeletedFalse(String platformId, Collection<UUID> ids);
    /** 分页查询平台内未删除 Prompt。 */
    @Query("""
            select prompt from PromptResource prompt
            where prompt.platformId = :platformId
              and prompt.deleted = false
              and (:reviewStatus is null or prompt.reviewStatus = :reviewStatus)
              and (:keyword = '' or lower(prompt.name) like concat('%', :keyword, '%'))
            """)
    Page<PromptResource> search(String platformId, SkillReviewStatus reviewStatus,
                                String keyword, Pageable pageable);

    /** 查询平台内的未删除 Prompt。 */
    Optional<PromptResource> findByPlatformIdAndIdAndDeletedFalse(String platformId, UUID id);

    /** 按规范化名称查询未删除 Prompt。 */
    Optional<PromptResource> findByPlatformIdAndNormalizedNameAndDeletedFalse(
            String platformId, String normalizedName);

    /** 查询满足审核、启用和公开条件的 Prompt 选项。 */
    List<PromptResource> findByPlatformIdAndReviewStatusAndEnabledTrueAndPublicationStatusAndDeletedFalseOrderByIdDesc(
            String platformId, SkillReviewStatus reviewStatus, SkillPublicationStatus publicationStatus);

    /** 锁定规范化名称，保护并发创建和修改。 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select prompt from PromptResource prompt
            where prompt.platformId = :platformId
              and prompt.normalizedName = :normalizedName
              and prompt.deleted = false
            """)
    Optional<PromptResource> findByPlatformIdAndNormalizedNameForUpdate(
            String platformId, String normalizedName);
}
