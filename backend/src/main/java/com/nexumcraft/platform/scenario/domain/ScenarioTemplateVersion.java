package com.nexumcraft.platform.scenario.domain;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * 已发布场景模板的不可变版本快照。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
@Entity
@Table(name = "scenario_template_versions")
public class ScenarioTemplateVersion extends BasePlatformEntity {
    @Column(name = "template_id", nullable = false)
    private UUID templateId;

    @Column(nullable = false)
    private int version;

    @Column(nullable = false, length = 128)
    private String name;

    @Column(nullable = false, length = 32)
    private String icon;

    @Column(nullable = false, length = 500)
    private String description;

    @Column(name = "prompt_id", nullable = false)
    private UUID promptId;

    @Column(name = "prompt_version_id", nullable = false)
    private UUID promptVersionId;

    @Column(name = "prompt_content", nullable = false, columnDefinition = "TEXT")
    private String promptContent;

    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    @Column(nullable = false)
    private boolean published;

    @Column(name = "published_by", length = 128)
    private String publishedBy;

    @Column(name = "published_at")
    private Instant publishedAt;

    protected ScenarioTemplateVersion() {
    }

    /**
     * 创建不可变的场景模板版本快照。
     *
     * @param snapshot 版本快照参数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public ScenarioTemplateVersion(Snapshot snapshot) {
        super(requirePlatformId(snapshot));
        validateSnapshot(snapshot);
        assignSnapshot(snapshot);
    }

    /**
     * 校验并返回平台标识，避免构造期间发生空指针。
     *
     * @param snapshot 版本快照参数
     * @return 平台标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    private static String requirePlatformId(Snapshot snapshot) {
        if (snapshot == null || snapshot.platformId() == null || snapshot.platformId().isBlank()) {
            throw new IllegalArgumentException("场景模板版本快照参数无效");
        }
        return snapshot.platformId();
    }

    /**
     * 校验版本快照的业务字段。
     *
     * @param snapshot 版本快照参数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    private static void validateSnapshot(Snapshot snapshot) {
        if (snapshot.templateId() == null || snapshot.version() < 1
                || snapshot.name() == null || snapshot.name().isBlank()
                || snapshot.icon() == null || snapshot.icon().isBlank()
                || snapshot.promptId() == null || snapshot.promptVersionId() == null
                || snapshot.promptContent() == null || snapshot.promptContent().isBlank()
                || snapshot.contentHash() == null || snapshot.contentHash().isBlank()
                || snapshot.publishedBy() == null || snapshot.publishedBy().isBlank()
                || snapshot.publishedAt() == null) {
            throw new IllegalArgumentException("场景模板版本快照参数无效");
        }
    }

    /**
     * 把已经校验的快照复制到不可变实体。
     *
     * @param snapshot 版本快照参数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    private void assignSnapshot(Snapshot snapshot) {
        this.templateId = snapshot.templateId();
        this.version = snapshot.version();
        this.name = snapshot.name().trim();
        this.icon = snapshot.icon().trim();
        this.description = snapshot.description() == null ? "" : snapshot.description().trim();
        this.promptId = snapshot.promptId();
        this.promptVersionId = snapshot.promptVersionId();
        this.promptContent = snapshot.promptContent();
        this.contentHash = snapshot.contentHash().trim();
        this.published = true;
        this.publishedBy = snapshot.publishedBy().trim();
        this.publishedAt = snapshot.publishedAt();
    }

    /**
     * 场景模板版本快照的创建参数。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public record Snapshot(String platformId, UUID templateId, int version, String name,
                           String icon, String description, UUID promptId, UUID promptVersionId,
                           String promptContent, String contentHash, String publishedBy,
                           Instant publishedAt) {
    }

    /**
     * 返回源模板标识。
     *
     * @return 源模板标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public UUID getTemplateId() { return templateId; }
    /**
     * 返回模板版本号。
     *
     * @return 模板版本号
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public int getVersion() { return version; }
    /**
     * 返回模板名称。
     *
     * @return 模板名称
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public String getName() { return name; }
    /**
     * 返回模板图标。
     *
     * @return 模板图标
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public String getIcon() { return icon; }
    /**
     * 返回模板描述。
     *
     * @return 模板描述
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public String getDescription() { return description; }
    /**
     * 返回 Prompt 标识。
     *
     * @return Prompt 标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public UUID getPromptId() { return promptId; }
    /**
     * 返回 Prompt 版本标识。
     *
     * @return Prompt 版本标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public UUID getPromptVersionId() { return promptVersionId; }
    /**
     * 返回 Prompt 正文快照。
     *
     * @return Prompt 正文快照
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public String getPromptContent() { return promptContent; }
    /**
     * 返回模板内容摘要。
     *
     * @return 模板内容摘要
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public String getContentHash() { return contentHash; }
    /**
     * 返回是否已发布。
     *
     * @return 是否已发布
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public boolean isPublished() { return published; }
    /**
     * 返回发布人。
     *
     * @return 发布人
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public String getPublishedBy() { return publishedBy; }
    /**
     * 返回发布时间。
     *
     * @return 发布时间
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public Instant getPublishedAt() { return publishedAt; }
}
