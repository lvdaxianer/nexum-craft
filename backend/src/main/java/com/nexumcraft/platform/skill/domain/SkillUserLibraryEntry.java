package com.nexumcraft.platform.skill.domain;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.UUID;

/** 用户把平台公共 Skill 加入个人库的绑定。 */
@Entity
@Table(name = "skill_user_library", uniqueConstraints = {
        @UniqueConstraint(name = "uk_skill_user_library_resource",
                columnNames = {"platform_id", "user_id", "skill_resource_id"})
})
public class SkillUserLibraryEntry extends BasePlatformEntity {
    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "skill_resource_id", nullable = false)
    private SkillResource skillResource;

    protected SkillUserLibraryEntry() {
        super();
    }

    /**
     * 创建用户与公共 Skill 的绑定。
     *
     * @param platformId 平台标识
     * @param userId 用户主键
     * @param skillResource 公共 Skill
     */
    public SkillUserLibraryEntry(String platformId, UUID userId, SkillResource skillResource) {
        super(platformId);
        if (userId == null || skillResource == null || skillResource.isPersonal()) {
            throw new SkillDomainException(SkillErrorCode.INVALID_RESOURCE);
        }
        this.userId = userId;
        this.skillResource = skillResource;
    }

    public UUID getUserId() {
        return userId;
    }

    public SkillResource getSkillResource() {
        return skillResource;
    }
}
