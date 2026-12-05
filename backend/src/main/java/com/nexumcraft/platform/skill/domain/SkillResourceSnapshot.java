package com.nexumcraft.platform.skill.domain;

import java.time.Instant;

/**
 * Skill 资源替换前的可恢复状态。
 *
 * @param draft 原文件和元数据
 * @param version 资源版本
 * @param lockVersion 乐观锁版本
 * @param reviewStatus 审核状态
 * @param reviewComment 审核意见
 * @param reviewedBy 审核人
 * @param reviewedAt 审核时间
 * @param enabled 启用状态
 * @param publicationStatus 发布状态
 * @param deleted 逻辑删除状态
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public record SkillResourceSnapshot(
        SkillResourceDraft draft,
        long version,
        Long lockVersion,
        SkillReviewStatus reviewStatus,
        String reviewComment,
        String reviewedBy,
        Instant reviewedAt,
        boolean enabled,
        SkillPublicationStatus publicationStatus,
        boolean deleted) {
}
