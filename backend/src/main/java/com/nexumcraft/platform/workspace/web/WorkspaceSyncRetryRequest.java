package com.nexumcraft.platform.workspace.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * 同步失败重试请求。
 *
 * @param scopeDir 受管目录
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public record WorkspaceSyncRetryRequest(
        @NotBlank
        @Pattern(regexp = "references|artifacts|git")
        String scopeDir) {
}
