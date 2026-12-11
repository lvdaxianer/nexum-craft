package com.nexumcraft.platform.scenario.web;

import java.time.Instant;

/**
 * 场景模板版本历史列表项响应。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
public record ScenarioTemplateVersionSummaryResponse(
        int version, String name, int promptVersion, int skillCount, String contentHash,
        String publishedBy, Instant publishedAt, boolean current) {
}
