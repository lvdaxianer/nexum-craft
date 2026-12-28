package com.nexumcraft.platform.prompt.web;

import com.nexumcraft.platform.prompt.domain.PromptResource;
import com.nexumcraft.platform.prompt.domain.PromptVersion;
import com.nexumcraft.platform.skill.domain.SkillPublicationStatus;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import java.util.List;
import java.util.UUID;

/** Prompt 列表卡片响应，不携带完整正文。 */
public record PromptCardResponse(
        UUID id,
        String name,
        String description,
        List<String> tags,
        String preview,
        int version,
        SkillReviewStatus reviewStatus,
        SkillPublicationStatus publicationStatus,
        boolean enabled,
        Long lockVersion) {
    private static final int MAX_PREVIEW_LENGTH = 240;

    /** 从资源和批量读取的当前版本组装卡片。 */
    public static PromptCardResponse from(PromptResource resource, PromptVersion version,
                                          List<String> tags) {
        String content = version == null || version.getContent() == null ? "" : version.getContent();
        return new PromptCardResponse(resource.getId(), resource.getName(), resource.getDescription(),
                tags == null ? List.of() : List.copyOf(tags), preview(content),
                resource.getCurrentVersion(), resource.getReviewStatus(), resource.getPublicationStatus(),
                resource.isEnabled(), resource.getLockVersion());
    }

    private static String preview(String content) {
        return content.length() <= MAX_PREVIEW_LENGTH
                ? content : content.substring(0, MAX_PREVIEW_LENGTH) + "…";
    }
}
