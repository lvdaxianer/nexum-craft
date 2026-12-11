package com.nexumcraft.platform.scenario.web;

import com.nexumcraft.platform.scenario.domain.ScenarioTemplateVersionSkill;
import java.util.UUID;

/**
 * 场景模板版本内的 Skill 只读快照响应。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
public record ScenarioTemplateVersionSkillResponse(UUID skillId, long skillVersion,
                                                   String skillName, String objectKey,
                                                   int sortOrder) {
    /**
     * 从持久化快照创建响应。
     *
     * @param skill 快照实体
     * @return Skill 快照响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public static ScenarioTemplateVersionSkillResponse from(ScenarioTemplateVersionSkill skill) {
        return new ScenarioTemplateVersionSkillResponse(skill.getSkillId(), skill.getSkillVersion(),
                skill.getSkillName(), skill.getObjectKey(), skill.getSortOrder());
    }
}
