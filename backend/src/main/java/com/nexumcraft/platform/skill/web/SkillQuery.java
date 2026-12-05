package com.nexumcraft.platform.skill.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * Skill 广场分页筛选参数。
 *
 * @param reviewStatus 审核 Tab
 * @param keyword 名称关键字
 * @param page 页码
 * @param pageSize 页大小
 */
public record SkillQuery(
        SkillReviewTab reviewStatus,
        @Size(max = 128) String keyword,
        @Min(1) Integer page,
        @Min(1) @Max(100) Integer pageSize) {
    /** 规范化分页参数。 */
    public SkillQuery {
        reviewStatus = reviewStatus == null ? SkillReviewTab.REVIEWED : reviewStatus;
        keyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        page = page == null || page < 1 ? 1 : page;
        pageSize = pageSize == null || pageSize < 1 ? 20 : pageSize;
    }
}
