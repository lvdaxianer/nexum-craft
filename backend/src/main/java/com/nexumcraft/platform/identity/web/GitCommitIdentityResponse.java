package com.nexumcraft.platform.identity.web;

/**
 * 当前用户 Git 提交人配置及回退后的最终身份。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-25
 */
public record GitCommitIdentityResponse(
        String gitName,
        String gitEmail,
        String userDisplayName,
        String userEmail,
        String resolvedName,
        String resolvedEmail) {
}
