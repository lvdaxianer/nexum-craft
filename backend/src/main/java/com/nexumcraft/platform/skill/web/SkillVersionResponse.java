package com.nexumcraft.platform.skill.web;

import java.util.UUID;

import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.domain.SkillResourceVersion;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import java.time.Instant;

/**
 * Skill 版本安全摘要，不暴露对象存储 Key。
 *
 * @param id 版本记录 ID
 * @param skillId 逻辑 Skill ID
 * @param name 逻辑 Skill 名称
 * @param description 版本描述
 * @param originalFilename 原始文件名
 * @param contentType 文件类型
 * @param fileSize 文件大小
 * @param sha256 文件摘要
 * @param version 版本号
 * @param lockVersion 版本乐观锁
 * @param reviewStatus 审核状态
 * @param reviewComment 审核意见
 * @param reviewedBy 审核人
 * @param reviewedAt 审核时间
 * @param current 是否为当前版本
 */
public record SkillVersionResponse(
        UUID id,
        UUID skillId,
        String name,
        String description,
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
        boolean current) {
    /**
     * 创建安全版本响应。
     *
     * @param resource 逻辑 Skill
     * @param version Skill 版本
     * @return 版本摘要
     */
    public static SkillVersionResponse from(SkillResource resource, SkillResourceVersion version) {
        return new SkillVersionResponse(
                version.getId(), resource.getId(), resource.getName(), version.getDescription(),
                version.getOriginalFilename(), version.getContentType(), version.getFileSize(),
                version.getSha256(), version.getVersion(), version.getLockVersion(),
                version.getReviewStatus(), version.getReviewComment(), version.getReviewedBy(),
                version.getReviewedAt(), resource.getVersion() == version.getVersion());
    }
}
