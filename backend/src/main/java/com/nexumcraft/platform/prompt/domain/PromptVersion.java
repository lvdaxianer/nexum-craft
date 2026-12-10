package com.nexumcraft.platform.prompt.domain;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.util.UUID;

/**
 * Prompt 正文的不可变版本。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-10
 */
@Entity
@Table(name = "prompt_versions", uniqueConstraints = {
        @UniqueConstraint(name = "uk_prompt_versions_number", columnNames = {"prompt_id", "version"})
})
public class PromptVersion extends BasePlatformEntity {
    @Column(name = "prompt_id", nullable = false)
    private UUID promptId;
    @Column(nullable = false)
    private int version;
    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    protected PromptVersion() {
        super();
    }

    private PromptVersion(String platformId, UUID promptId, int version, String content) {
        super(platformId);
        this.promptId = promptId;
        this.version = version;
        this.content = content;
    }

    /** 创建不可变 Prompt 版本。 */
    public static PromptVersion create(String platformId, UUID promptId, int version, String content) {
        if (platformId == null || platformId.isBlank() || promptId == null || version < 1
                || content == null || content.isBlank()) {
            throw new IllegalArgumentException("Prompt 版本参数无效");
        }
        return new PromptVersion(platformId, promptId, version, content);
    }

    public UUID getPromptId() { return promptId; }
    public int getVersion() { return version; }
    public String getContent() { return content; }
}
