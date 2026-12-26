package com.nexumcraft.platform.session.monitor;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * 验证监控最近目标键解析、规范化、UUID 提取与数量封顶。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
class SessionMonitorRecentKeyCodecTest {

    /**
     * 合法工作区与快速键被规范为小写 UUID 形式并按首次出现去重。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void normalizesValidKeysDeduplicatesAndDropsMalformedOnes() {
        UUID wsUuid = UUID.fromString("1A2B3C40-7777-4888-8999-000011112222".toLowerCase());
        UUID quickUuid = UUID.randomUUID();
        String wsKey = "workspace:" + wsUuid;
        String quickKey = "quick:" + quickUuid;
        List<String> raw = List.of(
                "  " + wsKey.toUpperCase().replace("WORKSPACE", "workspace") + " ",
                "bad-prefix:" + quickUuid,
                "workspace:not-a-uuid",
                quickKey,
                wsKey,
                "quick:1-2-3-4-5");

        List<String> normalized = SessionMonitorRecentKeyCodec.normalize(raw);

        assertThat(normalized).containsExactly(wsKey, quickKey);
        assertThat(SessionMonitorRecentKeyCodec.workspaceIds(normalized)).containsExactly(wsUuid);
        assertThat(SessionMonitorRecentKeyCodec.quickIds(normalized)).containsExactly(quickUuid);
    }

    /**
     * 规范化结果上限为 RECENT_KEYS_MAX 且空输入安全返回空列表。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void capsNormalizedResultAndHandlesNullOrEmpty() {
        List<String> many = java.util.stream.IntStream.range(0, 14)
                .mapToObj(i -> "quick:" + UUID.randomUUID())
                .toList();
        assertThat(SessionMonitorRecentKeyCodec.normalize(many)).hasSize(SessionMonitorConstants.RECENT_KEYS_MAX);
        assertThat(SessionMonitorRecentKeyCodec.normalize(List.of())).isEmpty();
        assertThat(SessionMonitorRecentKeyCodec.workspaceIds(List.of())).isEmpty();
        assertThat(SessionMonitorRecentKeyCodec.quickIds(List.of())).isEmpty();
    }
}
