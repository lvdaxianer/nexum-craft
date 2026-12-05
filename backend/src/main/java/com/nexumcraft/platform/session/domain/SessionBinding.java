package com.nexumcraft.platform.session.domain;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import com.nexumcraft.platform.project.domain.ProjectScenario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/** 项目工作区与 Nexum Runtime 会话的业务绑定。 */
@Entity
@Table(name = "nexum_session_bindings")
public class SessionBinding extends BasePlatformEntity {
    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "workspace_id", nullable = false)
    private Long workspaceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "scenario_key", nullable = false, length = 32)
    private ProjectScenario scenario;

    @Column(name = "session_id", nullable = false, length = 128)
    private String sessionId;

    @Column(name = "text_model_id", nullable = false)
    private Long textModelId;

    @Column(name = "multimodal_model_id", nullable = false)
    private Long multimodalModelId;

    @Lob
    @Column(name = "model_snapshot", nullable = false)
    private String modelSnapshot;

    @Column(name = "last_event_sequence", nullable = false)
    private Long lastEventSequence;

    @Version
    @Column(nullable = false)
    private Long version;

    protected SessionBinding() {
    }

    public SessionBinding(
            String platformId, Long projectId, Long workspaceId, ProjectScenario scenario,
            String sessionId, Long textModelId, Long multimodalModelId,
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
        this.version = 0L;
    }

    public Long getProjectId() { return projectId; }
    public Long getWorkspaceId() { return workspaceId; }
    public ProjectScenario getScenario() { return scenario; }
    public String getSessionId() { return sessionId; }
    public Long getTextModelId() { return textModelId; }
    public Long getMultimodalModelId() { return multimodalModelId; }
    public String getModelSnapshot() { return modelSnapshot; }
    public Long getLastEventSequence() { return lastEventSequence; }
    public Long getVersion() { return version; }
}
