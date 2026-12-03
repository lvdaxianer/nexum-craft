package com.nexumcraft.platform.model.web;

import com.nexumcraft.platform.model.domain.ModelConfiguration;
import com.nexumcraft.platform.model.domain.ModelCapability;
import com.nexumcraft.platform.model.domain.ModelServiceSource;
import com.nexumcraft.platform.model.domain.ModelType;
import java.util.List;

/**
 * 对外返回的模型配置摘要，不包含平台凭据。
 *
 * @param id 模型主键
 * @param name 模型名称
 * @param provider 服务来源
 * @param model 模型标识
 * @param type 模型类型
 * @param contextWindow 上下文长度
 * @param capabilities 能力标签
 * @param description 模型描述
 * @param enabled 是否启用
 * @param isDefault 是否为默认
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
public record ModelResponse(
        Long id,
        String name,
        ModelServiceSource provider,
        String model,
        ModelType type,
        int contextWindow,
        List<ModelCapability> capabilities,
        String description,
        boolean enabled,
        boolean isDefault) {
    /**
     * 规范化响应集合。
     */
    public ModelResponse {
        capabilities = capabilities == null ? List.of() : List.copyOf(capabilities);
    }

    /**
     * 将模型实体转换为安全响应。
     *
     * @param model 模型实体
     * @param capabilities 能力标签
     * @return 模型响应
     */
    public static ModelResponse from(ModelConfiguration model, List<ModelCapability> capabilities) {
        return new ModelResponse(
                model.getId(), model.getName(), model.getProvider(), model.getModel(),
                model.getType(), model.getContextWindow(), capabilities, model.getDescription(),
                model.isEnabled(), model.isDefault());
    }
}
