package com.nexumcraft.platform.skill.domain;

/**
 * Skill 审核状态。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public enum SkillReviewStatus {
    /** 等待审核。 */
    PENDING,
    /** 审核通过。 */
    APPROVED,
    /** 审核驳回。 */
    REJECTED
}
