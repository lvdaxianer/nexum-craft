package com.nexumcraft.platform.scenario.web;

import com.nexumcraft.platform.scenario.domain.ScenarioTemplate;
import com.nexumcraft.platform.skill.domain.SkillPublicationStatus;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import java.util.UUID;

/** 场景模板列表卡片响应，不携带 Prompt 正文和完整 Skill 快照。 */
public record ScenarioTemplateCardResponse(
        UUID id,
        String name,
        String icon,
        String description,
        UUID promptId,
        int promptVersion,
        int skillCount,
        SkillReviewStatus reviewStatus,
        SkillPublicationStatus publicationStatus,
        boolean enabled,
        Long lockVersion,
        boolean available,
        String unavailableReason,
        int publishedVersion) {
    public static ScenarioTemplateCardResponse from(ScenarioTemplate template, int promptVersion,
                                                     int skillCount, boolean available, String reason) {
        return new ScenarioTemplateCardResponse(template.getId(), template.getName(), template.getIcon(),
                template.getDescription(), template.getPromptId(), promptVersion, skillCount,
                template.getReviewStatus(), template.getPublicationStatus(), template.isEnabled(),
                template.getLockVersion(), available, reason, template.getPublishedVersion());
    }
}
