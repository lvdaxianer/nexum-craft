package com.nexumcraft.platform.project.web;

import java.util.UUID;

import com.nexumcraft.platform.model.domain.ModelConfiguration;
import com.nexumcraft.platform.model.domain.ModelType;

/**
 * 项目绑定模型的可展示摘要。
 *
 * @param id 模型 ID
 * @param name 模型名称
 * @param model 模型标识
 * @param type 模型类型
 * @param enabled 是否启用
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public record ModelSummary(UUID id, String name, String model, ModelType type, boolean enabled) {
    public static ModelSummary from(ModelConfiguration configuration) {
        return new ModelSummary(
                configuration.getId(), configuration.getName(), configuration.getModel(),
                configuration.getType(), configuration.isEnabled());
    }
}
