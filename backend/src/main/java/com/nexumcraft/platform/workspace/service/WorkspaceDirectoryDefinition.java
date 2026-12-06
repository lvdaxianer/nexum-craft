package com.nexumcraft.platform.workspace.service;

import java.util.List;

/**
 * 描述一个工作区顶层目录的用途和受管策略。
 *
 * @param relativePath 相对工作区根目录的路径
 * @param purpose 目录用途
 * @param writeGuidance 写入指导
 * @param managed 是否由平台监控
 * @param versioned 是否进入平台版本
 * @param recoverable 是否进入灾备恢复
 * @param excludedSegments 目录下默认排除的路径段
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public record WorkspaceDirectoryDefinition(
        String relativePath,
        String purpose,
        String writeGuidance,
        boolean managed,
        boolean versioned,
        boolean recoverable,
        List<String> excludedSegments) {

    /**
     * 创建目录定义并冻结默认排除规则。
     *
     * @param relativePath 相对工作区根目录的路径
     * @param purpose 目录用途
     * @param writeGuidance 写入指导
     * @param managed 是否由平台监控
     * @param versioned 是否进入平台版本
     * @param recoverable 是否进入灾备恢复
     * @param excludedSegments 目录下默认排除的路径段
     */
    public WorkspaceDirectoryDefinition {
        excludedSegments = List.copyOf(excludedSegments);
    }
}
