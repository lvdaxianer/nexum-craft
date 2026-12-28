package com.nexumcraft.platform.session.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** 快速会话的业务元数据聚合。 */
@Entity
@Table(name = "conversation_sessions")
public class ConversationSession extends BasePlatformEntity {
    public static final String DEFAULT_TITLE = "新会话";

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    /** 会话绑定的文本模型标识；凭据始终从模型配置实时解析。 */
    @Column(name = "text_model_id")
    private UUID textModelId;

    /** 会话绑定的多模态模型标识；凭据始终从模型配置实时解析。 */
    @Column(name = "multimodal_model_id")
    private UUID multimodalModelId;

    @Column(name = "runtime_session_id", nullable = false, length = 128)
    private String runtimeSessionId;

    @Column(name = "idempotency_key", length = 128)
    private String idempotencyKey;

    @Column(name = "idempotency_scope", nullable = false, length = 32)
    private String idempotencyScope;

    @Column(name = "request_fingerprint", length = 128)
    private String requestFingerprint;

    @Column(name = "personal_skill_fingerprint", length = 128)
    private String personalSkillFingerprint;

    @Column(name = "personal_skill_version")
    private Long personalSkillVersion;

    @Convert(converter = PersonalSkillNamesConverter.class)
    @Column(name = "personal_skill_names", nullable = false, columnDefinition = "TEXT")
    private List<String> personalSkillNames = List.of();

    @Column(nullable = false, length = 255)
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "title_source", nullable = false, length = 32)
    private ConversationSessionTitleSource titleSource;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ConversationSessionStatus status;

    @Column(name = "forked_from_id")
    private UUID forkedFromId;

    @Column(name = "last_message_at")
    private Instant lastMessageAt;

    @Column(name = "last_event_sequence", nullable = false)
    private long lastEventSequence;

    @Version
    @Column(nullable = false)
    private Long version;

    protected ConversationSession() {
    }

    /**
     * 创建一个新的快速会话元数据。
     *
     * @param platformId 平台标识
     * @param ownerId 创建者标识
     * @param workspaceId 临时工作区标识
     * @param runtimeSessionId Runtime 会话标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    public ConversationSession(
            String platformId, UUID ownerId, UUID workspaceId, String runtimeSessionId) {
        this(platformId, ownerId, workspaceId, runtimeSessionId, null, null);
    }

    /**
     * 创建带创建幂等索引的快速会话元数据。
     *
     * @param platformId 平台标识
     * @param ownerId 创建者标识
     * @param workspaceId 临时工作区标识
     * @param runtimeSessionId Runtime 会话标识
     * @param idempotencyKey 创建幂等键
     * @param requestFingerprint 请求指纹
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    public ConversationSession(
            String platformId, UUID ownerId, UUID workspaceId, String runtimeSessionId,
            String idempotencyKey, String requestFingerprint) {
        this(platformId, ownerId, workspaceId, runtimeSessionId,
                idempotencyKey, requestFingerprint, "CREATE");
    }

    public ConversationSession(
            String platformId, UUID ownerId, UUID workspaceId, String runtimeSessionId,
            String idempotencyKey, String requestFingerprint, String idempotencyScope) {
        this(platformId, ownerId, workspaceId, runtimeSessionId,
                idempotencyKey, requestFingerprint, idempotencyScope, null, null);
    }

    /** 创建带模型绑定的快速会话元数据。 */
    public ConversationSession(
            String platformId, UUID ownerId, UUID workspaceId, String runtimeSessionId,
            String idempotencyKey, String requestFingerprint, String idempotencyScope,
            UUID textModelId, UUID multimodalModelId) {
        super(platformId);
        this.ownerId = ownerId;
        this.workspaceId = workspaceId;
        this.textModelId = textModelId;
        this.multimodalModelId = multimodalModelId;
        this.runtimeSessionId = runtimeSessionId;
        this.idempotencyKey = idempotencyKey;
        this.requestFingerprint = requestFingerprint;
        this.idempotencyScope = idempotencyScope;
        this.title = DEFAULT_TITLE;
        this.titleSource = ConversationSessionTitleSource.DEFAULT;
        this.status = ConversationSessionStatus.ACTIVE;
        this.version = 0L;
    }

    /**
     * 创建 Fork 会话元数据。
     *
     * @param platformId 平台标识
     * @param ownerId 创建者标识
     * @param workspaceId 临时工作区标识
     * @param runtimeSessionId Runtime 会话标识
     * @param forkedFromId 来源会话标识
     * @return 新的 Fork 会话
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    public static ConversationSession fork(
            String platformId, UUID ownerId, UUID workspaceId,
            String runtimeSessionId, UUID forkedFromId) {
        return fork(platformId, ownerId, workspaceId, runtimeSessionId, forkedFromId, null, null);
    }

    public static ConversationSession fork(
            String platformId, UUID ownerId, UUID workspaceId, String runtimeSessionId,
            UUID forkedFromId, String idempotencyKey, String requestFingerprint) {
        return fork(platformId, ownerId, workspaceId, runtimeSessionId, forkedFromId,
                idempotencyKey, requestFingerprint, null, null);
    }

    /** 创建带源会话模型绑定的 Fork 会话。 */
    public static ConversationSession fork(
            String platformId, UUID ownerId, UUID workspaceId, String runtimeSessionId,
            UUID forkedFromId, String idempotencyKey, String requestFingerprint,
            UUID textModelId, UUID multimodalModelId) {
        ConversationSession session = new ConversationSession(
                platformId, ownerId, workspaceId, runtimeSessionId,
                idempotencyKey, requestFingerprint, "FORK", textModelId, multimodalModelId);
        session.forkedFromId = forkedFromId;
        return session;
    }

    public UUID getTextModelId() { return textModelId; }
    public UUID getMultimodalModelId() { return multimodalModelId; }

    /** 仅用于为历史会话补齐模型绑定，不保存 API Key。 */
    public void bindModels(UUID textModelId, UUID multimodalModelId) {
        this.textModelId = textModelId;
        this.multimodalModelId = multimodalModelId;
    }

    /**
     * 手动修改标题，并锁定自动标题行为。
     *
     * @param nextTitle 非空标题
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    public void rename(String nextTitle) {
        this.title = nextTitle;
        this.titleSource = ConversationSessionTitleSource.MANUAL;
    }

    /**
     * 应用 Runtime 生成的标题；手工标题不会被覆盖。
     *
     * @param generatedTitle Runtime 生成的标题
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    public void applyGeneratedTitle(String generatedTitle) {
        if (titleSource == ConversationSessionTitleSource.MANUAL
                || generatedTitle == null || generatedTitle.isBlank()) return;
        this.title = generatedTitle;
        this.titleSource = ConversationSessionTitleSource.GENERATED;
    }

    public void archive() { this.status = ConversationSessionStatus.ARCHIVED; }
    public void restore() { this.status = ConversationSessionStatus.ACTIVE; }
    public boolean isArchived() { return status == ConversationSessionStatus.ARCHIVED; }

    /**
     * 记录最近一条消息的时间。
     *
     * @param timestamp 消息时间
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    public void recordMessageAt(Instant timestamp) {
        if (timestamp != null && (lastMessageAt == null || timestamp.isAfter(lastMessageAt))) {
            lastMessageAt = timestamp;
        }
    }

    /** 记录已向浏览器转发的最大 Runtime 事件序号。 */
    public void recordEventSequence(long sequence) {
        if (sequence > lastEventSequence) lastEventSequence = sequence;
    }

    /** 记录最近一次完整成功的个人 Skill 同步指纹。 */
    public void recordPersonalSkillFingerprint(String fingerprint) {
        if (fingerprint == null || fingerprint.isBlank()) {
            throw new IllegalArgumentException("personal skill fingerprint is required");
        }
        personalSkillFingerprint = fingerprint;
    }

    /** 记录最近一次成功同步的个人 Skill 名称集合。 */
    public void recordPersonalSkillNames(List<String> names) {
        personalSkillNames = names == null ? List.of() : List.copyOf(names);
    }

    public UUID getOwnerId() { return ownerId; }
    public UUID getWorkspaceId() { return workspaceId; }
    public String getRuntimeSessionId() { return runtimeSessionId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getIdempotencyScope() { return idempotencyScope; }
    public String getRequestFingerprint() { return requestFingerprint; }
    public String getPersonalSkillFingerprint() { return personalSkillFingerprint; }
    public Long getPersonalSkillVersion() { return personalSkillVersion; }
    public List<String> getPersonalSkillNames() {
        return personalSkillNames == null ? List.of() : personalSkillNames;
    }

    /** 记录最近一次成功同步的用户个人 Skill 版本。 */
    public void recordPersonalSkillVersion(long skillVersion) {
        if (skillVersion < 1) throw new IllegalArgumentException("personal skill version is invalid");
        personalSkillVersion = skillVersion;
    }
    public String getTitle() { return title; }
    public ConversationSessionTitleSource getTitleSource() { return titleSource; }
    public ConversationSessionStatus getStatus() { return status; }
    public UUID getForkedFromId() { return forkedFromId; }
    public Instant getLastMessageAt() { return lastMessageAt; }
    public long getLastEventSequence() { return lastEventSequence; }
    public Long getVersion() { return version; }
}
