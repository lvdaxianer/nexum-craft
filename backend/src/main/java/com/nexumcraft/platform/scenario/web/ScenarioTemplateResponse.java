package com.nexumcraft.platform.scenario.web;

import com.nexumcraft.platform.scenario.domain.ScenarioTemplate;
import com.nexumcraft.platform.scenario.domain.ScenarioTemplateSkill;
import com.nexumcraft.platform.skill.domain.SkillPublicationStatus;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import java.util.List;
import java.util.UUID;

/** 场景模板 REST 响应。 */
public record ScenarioTemplateResponse(
        UUID id,
        String name,
        String icon,
        String description,
        UUID promptId,
        int promptVersion,
        String promptSnapshot,
        List<ScenarioTemplateSkillResponse> skills,
        SkillReviewStatus reviewStatus,
        SkillPublicationStatus publicationStatus,
        boolean enabled,
        Long lockVersion,
        boolean available,
        String unavailableReason,
        int publishedVersion) {
    /** 从聚合和快照创建响应。 */
    public static ScenarioTemplateResponse from(ScenarioTemplate template,
                                                List<ScenarioTemplateSkill> skills,
                                                boolean available, String reason) {
        return from(template, skills, 0, available, reason);
    }

    /** 从聚合和快照创建带 Prompt 版本号的响应。 */
    public static ScenarioTemplateResponse from(ScenarioTemplate template,
                                                List<ScenarioTemplateSkill> skills,
                                                int promptVersion,
                                                boolean available, String reason) {
        return new ScenarioTemplateResponse(template.getId(), template.getName(), template.getIcon(),
                template.getDescription(), template.getPromptId(), promptVersion, template.getPromptSnapshot(),
                skills.stream().map(ScenarioTemplateSkillResponse::from).toList(),
                template.getReviewStatus(), template.getPublicationStatus(), template.isEnabled(),
                template.getLockVersion(), available, reason, template.getPublishedVersion());
    }
}
