package com.nexumcraft.platform.scenario.domain;

import java.util.UUID;

/**
 * 场景模板草稿字段。
 *
 * @param name 模板名称
 * @param icon 模板图标
 * @param description 模板描述
 * @param promptId Prompt 标识
 * @param promptVersionId Prompt 版本标识
 * @param promptSnapshot Prompt 正文快照
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
public record ScenarioTemplateDraft(String name, String icon, String description,
                                    UUID promptId, UUID promptVersionId, String promptSnapshot) {
}
