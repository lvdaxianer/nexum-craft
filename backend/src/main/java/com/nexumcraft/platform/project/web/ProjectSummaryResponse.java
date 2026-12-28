package com.nexumcraft.platform.project.web;

/** 项目列表顶部状态汇总响应。 */
public record ProjectSummaryResponse(long activeCount, long archivedCount) {
}
