package com.nexumcraft.platform.common.nexum;

import java.util.Set;

/**
 * 集中维护浏览器 Chat Surface 可读取的 Nexum Runtime 元数据路径。
 */
public final class NexumRuntimePathPolicy {
    private static final Set<String> READ_ONLY_METADATA_PATHS = Set.of(
            "/api/nexum/capabilities",
            "/api/nexum/model",
            "/api/nexum/providers",
            "/api/experimental/nexum/models",
            "/api/experimental/nexum/attachment-limits",
            "/api/nexum/skills");

    private NexumRuntimePathPolicy() {
    }

    /**
     * 判断请求是否属于允许转发的只读 Runtime 元数据路径。
     *
     * @param path Runtime 请求路径
     * @param method HTTP 请求方法
     * @return 仅当路径在白名单且请求方法为 GET 时返回 true
     */
    public static boolean isReadOnlyMetadataPath(String path, String method) {
        return "GET".equalsIgnoreCase(method) && READ_ONLY_METADATA_PATHS.contains(path);
    }
}
