package com.nexumcraft.platform.model.domain;

import java.util.List;

/**
 * 模型配置的领域写入值对象，隔离 Web 请求与持久化实体。
 *
 * @param name 模型展示名称
 * @param provider 服务来源
 * @param model 模型标识
 * @param type 模型类型
 * @param contextWindow 上下文长度
 * @param capabilities 能力标签
 * @param description 模型描述
 * @param enabled 是否启用
 * @param isDefault 是否为类型默认模型
 * @param accessUrl 服务访问 URL
 * @param apiKey API Key 明文，仅在服务层转换为密文
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
public record ModelConfigurationDraft(
        String name,
        ModelServiceSource provider,
        String model,
        ModelType type,
        int contextWindow,
        List<ModelCapability> capabilities,
        String description,
        boolean enabled,
        boolean isDefault,
        String accessUrl,
        String apiKey) {
    /**
     * 规范化领域写入值，避免集合被外部调用方修改。
     */
    public ModelConfigurationDraft {
        capabilities = capabilities == null ? List.of() : List.copyOf(capabilities);
        description = description == null ? "" : description;
        accessUrl = accessUrl == null ? "" : accessUrl.trim();
        apiKey = apiKey == null ? "" : apiKey;
    }
}
