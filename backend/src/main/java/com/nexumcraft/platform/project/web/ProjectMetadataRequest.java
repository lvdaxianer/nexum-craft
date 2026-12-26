package com.nexumcraft.platform.project.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 项目名称和描述的部分更新请求。
 *
 * @param name 项目名称
 * @param description 项目描述
 * @param context 项目长期上下文
 * @author lvdaxianer@yeah.net
 * @date 2026-12-13
 */
public record ProjectMetadataRequest(
        @NotBlank @Size(max = 128) String name,
        @Size(max = 500) String description,
        @Size(max = 32000) String context) {
    public ProjectMetadataRequest {
        description = description == null ? "" : description;
        context = context == null ? "" : context;
    }
}
