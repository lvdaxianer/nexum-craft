package com.nexumcraft.platform.model.web;

import jakarta.validation.constraints.NotNull;

/**
 * 模型启停请求。
 *
 * @param enabled 是否启用模型
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
public record ModelEnabledRequest(@NotNull Boolean enabled) {
}
