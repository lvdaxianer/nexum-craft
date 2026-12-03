package com.nexumcraft.platform.model.domain;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.List;

/**
 * 平台范围内可供项目和 Agent 使用的模型配置摘要。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
@Entity
@Table(name = "model_configurations")
public class ModelConfiguration extends BasePlatformEntity {
    @Column(nullable = false, length = 128)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 64)
    private ModelServiceSource provider;

    @Column(name = "model_identifier", nullable = false, length = 128)
    private String model;

    @Enumerated(EnumType.STRING)
    @Column(name = "model_type", nullable = false, length = 32)
    private ModelType type;

    @Column(name = "context_window", nullable = false)
    private int contextWindow;

    @Column(name = "capabilities_json", nullable = false, columnDefinition = "TEXT")
    private String capabilitiesJson;

    @Column(length = 500)
    private String description;

    @Column(nullable = false)
    private boolean enabled;

    @Column(name = "is_default", nullable = false)
    private boolean isDefault;

    @Column(name = "default_slot", length = 32)
    private String defaultSlot;

    @Column(name = "access_url", nullable = false, length = 512)
    private String accessUrl;

    @Column(name = "api_key_ciphertext", columnDefinition = "TEXT")
    private String apiKeyCiphertext;

    @Enumerated(EnumType.STRING)
    @Column(name = "probe_status", length = 32)
    private ModelProbeStatus probeStatus;

    @Column(name = "probe_latency_ms")
    private Long probeLatencyMs;

    @Column(name = "probe_at")
    private Instant probeAt;

    @Column(name = "probe_message", length = 500)
    private String probeMessage;

    @Column(name = "probed_capabilities_json", columnDefinition = "TEXT")
    private String probedCapabilitiesJson;

    @Version
    @Column(nullable = false)
    private Long version;

    /**
     * 提供给 JPA 的无参构造函数。
     */
    protected ModelConfiguration() {
    }

    /**
     * 创建模型配置。
     *
     * @param platformId 平台标识
     * @param draft 模型写入值
     * @param capabilitiesJson 能力标签 JSON
     * @param apiKeyCiphertext API Key 密文
     */
    public ModelConfiguration(
            String platformId, ModelConfigurationDraft draft, String capabilitiesJson,
            String apiKeyCiphertext) {
        super(platformId);
        apply(draft, capabilitiesJson);
        this.apiKeyCiphertext = apiKeyCiphertext;
        version = 0L;
    }

    /**
     * 更新模型允许修改的字段。
     *
     * @param draft 模型写入值
     * @param capabilitiesJson 能力标签 JSON
     */
    public void update(ModelConfigurationDraft draft, String capabilitiesJson, String apiKeyCiphertext) {
        apply(draft, capabilitiesJson);
        accessUrl = draft.accessUrl();
        if (apiKeyCiphertext != null) {
            this.apiKeyCiphertext = apiKeyCiphertext;
        }
    }

    /**
     * 应用模型配置字段。
     *
     * @param draft 模型写入值
     * @param capabilitiesJson 能力标签 JSON
     */
    private void apply(ModelConfigurationDraft draft, String capabilitiesJson) {
        name = draft.name();
        provider = draft.provider();
        model = draft.model();
        type = draft.type();
        contextWindow = draft.contextWindow();
        this.capabilitiesJson = capabilitiesJson;
        description = draft.description();
        enabled = draft.enabled();
        isDefault = draft.isDefault();
        defaultSlot = draft.isDefault() ? draft.type().name() : null;
        accessUrl = draft.accessUrl();
    }

    /**
     * 保存最近一次探测结果。
     *
     * @param result 探测结果
     * @param capabilitiesJson 探测到的能力 JSON
     */
    public void updateProbe(ModelProbeStatus status, Long latencyMs, Instant checkedAt,
            String message, String capabilitiesJson) {
        probeStatus = status;
        probeLatencyMs = latencyMs;
        probeAt = checkedAt;
        probeMessage = message;
        probedCapabilitiesJson = capabilitiesJson;
    }

    /**
     * 修改启用状态。
     *
     * @param enabled 是否启用
     */
    public void changeEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * 修改默认状态。
     *
     * @param isDefault 是否为默认模型
     */
    public void changeDefault(boolean isDefault) {
        this.isDefault = isDefault;
        this.defaultSlot = isDefault ? type.name() : null;
    }

    public String getName() { return name; }
    public ModelServiceSource getProvider() { return provider; }
    public String getModel() { return model; }
    public ModelType getType() { return type; }
    public int getContextWindow() { return contextWindow; }
    public String getCapabilitiesJson() { return capabilitiesJson; }
    public String getDescription() { return description; }
    public boolean isEnabled() { return enabled; }
    public boolean isDefault() { return isDefault; }
    public String getAccessUrl() { return accessUrl; }
    public String getApiKeyCiphertext() { return apiKeyCiphertext; }
    public ModelProbeStatus getProbeStatus() { return probeStatus; }
    public Long getProbeLatencyMs() { return probeLatencyMs; }
    public Instant getProbeAt() { return probeAt; }
    public String getProbeMessage() { return probeMessage; }
    public String getProbedCapabilitiesJson() { return probedCapabilitiesJson; }
}
