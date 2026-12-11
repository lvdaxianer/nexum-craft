package com.nexumcraft.platform.scenario.web;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * 场景模板版本只读详情响应。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
public record ScenarioTemplateVersionDetailResponse(
        int version, String name, String icon, String description,
        UUID promptId, UUID promptVersionId, String promptContent,
        List<ScenarioTemplateVersionSkillResponse> skills, String contentHash,
        String publishedBy, Instant publishedAt, boolean current) {
}
