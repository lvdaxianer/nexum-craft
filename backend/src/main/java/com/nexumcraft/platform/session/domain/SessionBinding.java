package com.nexumcraft.platform.session.domain;

import java.util.UUID;
import java.util.List;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import com.nexumcraft.platform.project.domain.ProjectScenario;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** 项目工作区与 Nexum Runtime 会话的业务绑定。 */
@Entity
@Table(name = "nexum_session_bindings")
public class SessionBinding extends BasePlatformEntity {
    @Column(name = "project_id", nullable = false)
    private UUID projectId;

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "scenario_key", nullable = false, length = 32)
    private ProjectScenario scenario;

    @Column(name = "session_id", nullable = false, length = 128)
    private String sessionId;

    @Column(name = "text_model_id", nullable = false)
    private UUID textModelId;

    @Column(name = "multimodal_model_id", nullable = false)
    private UUID multimodalModelId;

    @Column(name = "model_snapshot", nullable = false, columnDefinition = "TEXT")
    private String modelSnapshot;

    @Column(name = "last_event_sequence", nullable = false)
    private Long lastEventSequence;

    @Column(name = "personal_skill_fingerprint", length = 128)
    private String personalSkillFingerprint;

    @Column(name = "personal_skill_version")
    private Long personalSkillVersion;

    @Convert(converter = PersonalSkillNamesConverter.class)
    @Column(name = "personal_skill_names", nullable = false, columnDefinition = "TEXT")
    private List<String> personalSkillNames = List.of();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private SessionBindingStatus status;

    @Version
    @Column(nullable = false)
    private Long version;

    protected SessionBinding() {
    }

    public SessionBinding(
            String platformId, UUID projectId, UUID workspaceId, ProjectScenario scenario,
            String sessionId, UUID textModelId, UUID multimodalModelId,
            String modelSnapshot, long lastEventSequence) {
        super(platformId);
        this.projectId = projectId;
        this.workspaceId = workspaceId;
        this.scenario = scenario;
        this.sessionId = sessionId;
        this.textModelId = textModelId;
        this.multimodalModelId = multimodalModelId;
        this.modelSnapshot = modelSnapshot;
        this.lastEventSequence = lastEventSequence;
        this.status = SessionBindingStatus.ACTIVE;
        this.version = 0L;
    }

    public void archive() { this.status = SessionBindingStatus.ARCHIVED; }
    public void markBroken() { this.status = SessionBindingStatus.BROKEN; }
    public void markActive() { this.status = SessionBindingStatus.ACTIVE; }
    public void recordEventSequence(long sequence) {
        if (sequence > lastEventSequence) this.lastEventSequence = sequence;
    }

    /**
     * 记录最近一次完整成功的个人 Skill 同步指纹。
     *
     * @param fingerprint 同步集合指纹，不能为空
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public void recordPersonalSkillFingerprint(String fingerprint) {
        if (fingerprint == null || fingerprint.isBlank()) {
            throw new IllegalArgumentException("personal skill fingerprint is required");
        }
        personalSkillFingerprint = fingerprint;
    }

    /**
     * 记录最近一次成功同步的个人 Skill 名称集合。
     *
     * @param names 已成功注入 Runtime 的 Skill 名称
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public void recordPersonalSkillNames(List<String> names) {
        personalSkillNames = names == null ? List.of() : List.copyOf(names);
    }

    public UUID getProjectId() { return projectId; }
    public UUID getWorkspaceId() { return workspaceId; }
    public ProjectScenario getScenario() { return scenario; }
    public String getSessionId() { return sessionId; }
    public UUID getTextModelId() { return textModelId; }
    public UUID getMultimodalModelId() { return multimodalModelId; }
    public String getModelSnapshot() { return modelSnapshot; }
    public Long getLastEventSequence() { return lastEventSequence; }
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
    public SessionBindingStatus getStatus() { return status; }
    public Long getVersion() { return version; }
}
