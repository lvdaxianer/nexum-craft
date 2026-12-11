package com.nexumcraft.platform.prompt.web;

import com.nexumcraft.platform.prompt.domain.PromptResource;
import com.nexumcraft.platform.prompt.domain.PromptVersion;
import java.time.Instant;
import java.util.UUID;

/** Prompt 不可变版本的只读详情。 */
public record PromptVersionDetailResponse(
        UUID id,
        UUID promptId,
        int version,
        String content,
        Instant createdAt,
        boolean current) {
    /** 从资源和版本创建只读详情。 */
    public static PromptVersionDetailResponse from(PromptResource resource, PromptVersion version) {
        return new PromptVersionDetailResponse(
                version.getId(), resource.getId(), version.getVersion(), version.getContent(),
                version.getCreatedAt(), resource.getCurrentVersion() == version.getVersion());
    }
}
