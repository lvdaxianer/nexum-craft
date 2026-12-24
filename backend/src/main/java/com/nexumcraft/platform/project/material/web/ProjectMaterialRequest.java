package com.nexumcraft.platform.project.material.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** 项目资料创建或更新请求。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-24
 */
public record ProjectMaterialRequest(
        @NotBlank @Size(max = 160) String title,
        @Size(max = 200_000) String content,
        @Size(max = 128) String groupName,
        List<@Size(max = 64) String> tags,
        @NotNull Long version,
        Boolean aiSearchable) {
    /** 规范化可选资料字段。 */
    public ProjectMaterialRequest {
        content = content == null ? "" : content;
        groupName = groupName == null || groupName.isBlank() ? null : groupName.trim();
        tags = tags == null ? List.of() : tags.stream()
                .filter(tag -> tag != null && !tag.isBlank())
                .map(String::trim)
                .distinct()
                .limit(16)
                .toList();
        aiSearchable = aiSearchable == null || aiSearchable;
    }
}
