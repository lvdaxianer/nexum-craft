package com.nexumcraft.platform.skill.web;

import com.nexumcraft.platform.skill.domain.SkillPublicationStatus;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import java.time.Instant;

/**
 * Skill 资源安全摘要，不暴露 Dinghai 对象 Key。
 */
public record SkillResponse(
        Long id,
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
        SkillPublicationStatus publicationStatus) {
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
                resource.getReviewedAt(), resource.isEnabled(), resource.getPublicationStatus());
    }
}
