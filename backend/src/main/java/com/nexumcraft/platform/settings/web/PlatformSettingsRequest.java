package com.nexumcraft.platform.settings.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 更新平台设置的请求。 */
public record PlatformSettingsRequest(
        @NotBlank(message = "平台根目录不能为空")
        @Size(max = 1024, message = "平台根目录长度不能超过 1024 个字符")
        String rootDirectory,
        @NotBlank(message = "运行环境不能为空")
        @Pattern(regexp = "docker|podman|host", message = "运行环境不受支持")
        String runtime,
        @NotNull @Min(1) @Max(256) Integer cpuQuota,
        @NotNull @Min(1) @Max(1024) Integer memoryQuota,
        @NotNull @Min(1) @Max(10000) Integer storageQuota) {
}
