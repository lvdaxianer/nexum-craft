package com.nexumcraft.platform.dashboard.web;

/** 工作台最近活动摘要。 */
public record DashboardActivityResponse(
        Long id,
        String title,
        String detail,
        String timestamp,
        String tone) {
}
