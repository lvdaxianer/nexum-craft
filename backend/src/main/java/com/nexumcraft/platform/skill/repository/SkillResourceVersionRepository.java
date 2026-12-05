package com.nexumcraft.platform.skill.repository;

import com.nexumcraft.platform.skill.domain.SkillResourceVersion;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

/**
 * Skill 不可变版本持久化端口。
 */
public interface SkillResourceVersionRepository extends JpaRepository<SkillResourceVersion, Long> {
    /**
     * 按逻辑资源和版本查询。
     *
     * @param resourceId 逻辑资源 ID
     * @param version 版本号
     * @return 版本
     */
    Optional<SkillResourceVersion> findBySkillResourceIdAndVersion(Long resourceId, long version);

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
            Long resourceId, long version);

    /**
     * 获取逻辑资源的最大版本号。
     *
     * @param resourceId 逻辑资源 ID
     * @return 最大版本号，无版本时返回 0
     */
    @Query("select coalesce(max(version.version), 0) from SkillResourceVersion version "
            + "where version.skillResource.id = :resourceId")
    long findMaxVersionBySkillResourceId(Long resourceId);

    /**
     * 按版本号倒序读取版本历史。
     *
     * @param resourceId 逻辑资源 ID
     * @return 版本历史
     */
    List<SkillResourceVersion> findBySkillResourceIdOrderByVersionDesc(Long resourceId);

    /**
     * 检查同一逻辑资源是否已有相同摘要。
     *
     * @param resourceId 逻辑资源 ID
     * @param sha256 文件摘要
     * @return 是否重复
     */
    boolean existsBySkillResourceIdAndSha256(Long resourceId, String sha256);
}
