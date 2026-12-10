package com.nexumcraft.platform.prompt.web;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.prompt.domain.PromptResource;
import com.nexumcraft.platform.prompt.domain.PromptVersion;
import com.nexumcraft.platform.skill.domain.SkillPublicationStatus;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import java.util.List;
import java.util.UUID;

/** Prompt 资源的安全响应模型。 */
public record PromptResponse(
        UUID id,
        String name,
        String description,
        List<String> tags,
        String content,
        int currentVersion,
        SkillReviewStatus reviewStatus,
        SkillPublicationStatus publicationStatus,
        boolean enabled,
        Long lockVersion) {
    /** 从资源和当前版本创建响应。 */
    public static PromptResponse from(PromptResource resource, PromptVersion version,
                                      ObjectMapper objectMapper) {
        List<String> tags;
        try {
            tags = objectMapper.readValue(resource.getTagsJson(), objectMapper.getTypeFactory()
                    .constructCollectionType(List.class, String.class));
        } catch (JsonProcessingException exception) {
            tags = List.of();
        }
        return new PromptResponse(resource.getId(), resource.getName(), resource.getDescription(), tags,
                version == null ? "" : version.getContent(), resource.getCurrentVersion(),
                resource.getReviewStatus(), resource.getPublicationStatus(), resource.isEnabled(),
                resource.getLockVersion());
    }
}
