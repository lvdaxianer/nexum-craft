package com.nexumcraft.platform.settings.web;

/** 平台设置响应。 */
public record PlatformSettingsResponse(
        String rootDirectory,
        String runtime,
        Integer cpuQuota,
        Integer memoryQuota,
        Integer storageQuota) {
}
