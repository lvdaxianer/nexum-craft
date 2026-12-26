package com.nexumcraft.platform.common.nexum;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * 验证 Nexum Runtime 只读元数据桥接白名单边界。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
class NexumRuntimePathPolicyTest {

    /**
     * 验证附件限制元数据仅允许 GET 读取。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void allowsAttachmentLimitsOnlyForGetRequests() {
        assertThat(NexumRuntimePathPolicy.isReadOnlyMetadataPath(
                "/api/experimental/nexum/attachment-limits", "GET")).isTrue();
        assertThat(NexumRuntimePathPolicy.isReadOnlyMetadataPath(
                "/api/experimental/nexum/attachment-limits", "POST")).isFalse();
    }

    /**
     * 验证未知元数据路径保持拒绝且既有白名单不回退。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void rejectsUnknownMetadataPathsAndKeepsExistingWhitelist() {
        assertThat(NexumRuntimePathPolicy.isReadOnlyMetadataPath(
                "/api/experimental/nexum/other-limits", "GET")).isFalse();
        assertThat(NexumRuntimePathPolicy.isReadOnlyMetadataPath(
                "/api/nexum/skills", "GET")).isTrue();
    }
}
