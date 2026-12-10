package com.nexumcraft.platform.scenario.web;

import com.nexumcraft.platform.scenario.domain.ScenarioTemplateSkill;
import java.util.UUID;

/** 场景模板 Skill 快照安全摘要。 */
public record ScenarioTemplateSkillResponse(UUID id, String name, long version) {
    /** 从 Skill 快照创建响应。 */
    public static ScenarioTemplateSkillResponse from(ScenarioTemplateSkill skill) {
        return new ScenarioTemplateSkillResponse(skill.getSkillId(), skill.getSkillName(),
                skill.getSkillVersion());
    }
}
