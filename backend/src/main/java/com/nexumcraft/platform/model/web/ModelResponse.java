package com.nexumcraft.platform.model.web;

import java.util.UUID;

import com.nexumcraft.platform.model.domain.ModelConfiguration;
import com.nexumcraft.platform.model.domain.ModelCapability;
import com.nexumcraft.platform.model.domain.ModelServiceSource;
import com.nexumcraft.platform.model.domain.ModelType;
import com.nexumcraft.platform.model.domain.ModelProbeStatus;
import java.time.Instant;
import java.util.List;

/**
 * 对外返回的模型配置摘要，不包含平台凭据原文。
 *
 * @param id 模型主键
 * @param name 模型名称
 * @param provider 服务来源
 * @param model 模型标识
 * @param type 模型类型
 * @param contextWindow 上下文长度
 * @param maxOutputTokens 最大输出 token 数
 * @param capabilities 能力标签
 * @param description 模型描述
 * @param enabled 是否启用
 * @param accessUrl 服务访问 URL
 * @param apiKeyConfigured 是否已配置 API Key
 * @param apiKeyMasked 脱敏 API Key
 * @param probeStatus 最近探测状态
 * @param probeLatencyMs 最近探测耗时
 * @param probeAt 最近探测时间
 * @param probeMessage 最近探测说明
 * @param probedCapabilities 最近探测到的能力
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
public record ModelResponse(
        UUID id,
        String name,
        ModelServiceSource provider,
        String model,
        ModelType type,
        int contextWindow,
        int maxOutputTokens,
        List<ModelCapability> capabilities,
        String description,
        boolean enabled,
        String accessUrl,
        boolean apiKeyConfigured,
        String apiKeyMasked,
        ModelProbeStatus probeStatus,
        Long probeLatencyMs,
        Instant probeAt,
        String probeMessage,
        List<ModelCapability> probedCapabilities) {
    /**
     * 规范化响应集合。
     */
    public ModelResponse {
        capabilities = capabilities == null ? List.of() : List.copyOf(capabilities);
        probedCapabilities = probedCapabilities == null ? List.of() : List.copyOf(probedCapabilities);
        accessUrl = accessUrl == null ? "" : accessUrl;
        apiKeyMasked = apiKeyMasked == null ? "" : apiKeyMasked;
    }

    /**
     * 将模型实体转换为安全响应。
     *
     * @param model 模型实体
     * @param capabilities 能力标签
     * @param apiKeyMasked 脱敏 API Key
     * @param probedCapabilities 最近探测到的能力
     * @return 模型响应
     */
    public static ModelResponse from(ModelConfiguration model, List<ModelCapability> capabilities,
            String apiKeyMasked, List<ModelCapability> probedCapabilities) {
        return new ModelResponse(
                model.getId(), model.getName(), model.getProvider(), model.getModel(),
                model.getType(), model.getContextWindow(), model.getMaxOutputTokens(), capabilities, model.getDescription(),
                model.isEnabled(), model.getAccessUrl(),
                model.getApiKeyCiphertext() != null, apiKeyMasked, model.getProbeStatus(),
                model.getProbeLatencyMs(), model.getProbeAt(), model.getProbeMessage(), probedCapabilities);
    }
}
