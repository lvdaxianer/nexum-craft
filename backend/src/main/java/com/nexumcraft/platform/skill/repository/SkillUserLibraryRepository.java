package com.nexumcraft.platform.skill.repository;

import com.nexumcraft.platform.skill.domain.SkillUserLibraryEntry;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** 用户个人 Skill 库绑定的持久化端口。 */
public interface SkillUserLibraryRepository extends JpaRepository<SkillUserLibraryEntry, UUID> {
    /** 查询用户个人库中的公共 Skill 绑定。 */
    List<SkillUserLibraryEntry> findByPlatformIdAndUserIdOrderByCreatedAtDesc(
            String platformId, UUID userId);

    /** 查询用户是否已经绑定指定公共 Skill。 */
    Optional<SkillUserLibraryEntry> findByPlatformIdAndUserIdAndSkillResourceId(
            String platformId, UUID userId, UUID skillResourceId);

    /** 删除用户与指定公共 Skill 的绑定。 */
    void deleteByPlatformIdAndUserIdAndSkillResourceId(
            String platformId, UUID userId, UUID skillResourceId);
}
