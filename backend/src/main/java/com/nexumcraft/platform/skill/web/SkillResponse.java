package com.nexumcraft.platform.skill.web;

import java.util.UUID;

import com.nexumcraft.platform.skill.domain.SkillPublicationStatus;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.domain.SkillResourceVersion;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import java.time.Instant;

/**
 * Skill 资源安全摘要，不暴露 Dinghai 对象 Key。
 */
public record SkillResponse(
        UUID id,
        String name,
        String description,
        String tags,
        String originalFilename,
        String contentType,
        long fileSize,
        String sha256,
        long version,
        Long lockVersion,
        SkillReviewStatus reviewStatus,
        String reviewComment,
        String reviewedBy,
        Instant reviewedAt,
        boolean enabled,
        SkillPublicationStatus publicationStatus,
        boolean current,
        Long resourceLockVersion,
        boolean globalReferenced,
        boolean personal) {
    /**
     * 从领域资源创建安全响应。
     *
     * @param resource Skill 资源
     * @return Skill 摘要
     */
    public static SkillResponse from(SkillResource resource) {
        return new SkillResponse(
                resource.getId(), resource.getName(), resource.getDescription(), resource.getTagsJson(),
                resource.getOriginalFilename(), resource.getContentType(), resource.getFileSize(),
                resource.getSha256(), resource.getVersion(), resource.getLockVersion(),
                resource.getReviewStatus(), resource.getReviewComment(), resource.getReviewedBy(),
                resource.getReviewedAt(), resource.isEnabled(), resource.getPublicationStatus(),
                true, resource.getLockVersion(), resource.isGlobalReferenced(), resource.isPersonal());
    }

    /**
     * 从不可变版本创建列表响应。
     *
     * @param resource 逻辑 Skill
     * @param version Skill 版本
     * @return 版本摘要
     */
    public static SkillResponse from(SkillResource resource, SkillResourceVersion version) {
        boolean current = resource.getVersion() == version.getVersion();
        return new SkillResponse(
                resource.getId(), resource.getName(), version.getDescription(), version.getTagsJson(),
                version.getOriginalFilename(), version.getContentType(), version.getFileSize(),
                version.getSha256(), version.getVersion(), version.getLockVersion(),
                version.getReviewStatus(), version.getReviewComment(), version.getReviewedBy(),
                version.getReviewedAt(), current && resource.isEnabled(),
                current ? resource.getPublicationStatus() : SkillPublicationStatus.OFFLINE,
                current, resource.getLockVersion(), resource.isGlobalReferenced(), resource.isPersonal());
    }
}
