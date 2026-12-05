package com.nexumcraft.platform.dashboard.web;

/** 工作台平台概览统计。 */
public record DashboardStatsResponse(
        long projectCount,
        long workspaceCount,
        long activeTaskCount) {
}
