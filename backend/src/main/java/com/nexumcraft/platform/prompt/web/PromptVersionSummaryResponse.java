package com.nexumcraft.platform.prompt.web;

import com.nexumcraft.platform.prompt.domain.PromptResource;
import com.nexumcraft.platform.prompt.domain.PromptVersion;
import java.time.Instant;
import java.util.UUID;

/** Prompt 不可变版本的列表摘要。 */
public record PromptVersionSummaryResponse(
        UUID id,
        UUID promptId,
        int version,
        Instant createdAt,
        boolean current) {
    /** 从资源和版本创建安全摘要。 */
    public static PromptVersionSummaryResponse from(PromptResource resource, PromptVersion version) {
        return new PromptVersionSummaryResponse(
                version.getId(), resource.getId(), version.getVersion(), version.getCreatedAt(),
                resource.getCurrentVersion() == version.getVersion());
    }
}
