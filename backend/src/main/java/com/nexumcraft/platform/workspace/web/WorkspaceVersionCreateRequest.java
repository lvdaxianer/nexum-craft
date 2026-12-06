package com.nexumcraft.platform.workspace.web;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * 手动生成工作区版本请求。
 *
 * @param scopeDir 受管目录
 * @param label 版本说明
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public record WorkspaceVersionCreateRequest(
        @Pattern(regexp = "references|artifacts|git") String scopeDir,
        @Size(max = 128) String label) {
}
