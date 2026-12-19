package com.nexumcraft.platform.skill.web;

import java.util.List;

/**
 * Skill 批量上传响应。
 *
 * @param skills 本次创建或更新的 Skill 资源
 * @author lvdaxianer@yeah.net
 * @date 2026-12-19
 */
public record SkillUploadResponse(List<SkillResponse> skills) {
    /**
     * 创建不可变响应列表。
     */
    public SkillUploadResponse {
        skills = List.copyOf(skills);
    }
}
