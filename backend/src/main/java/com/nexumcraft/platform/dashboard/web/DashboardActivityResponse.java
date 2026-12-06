package com.nexumcraft.platform.dashboard.web;

import java.util.UUID;

/** 工作台最近活动摘要。 */
public record DashboardActivityResponse(
        UUID id,
        String title,
        String detail,
        String timestamp,
        String tone) {
}
