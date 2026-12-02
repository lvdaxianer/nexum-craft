package com.nexumcraft.platform.auth.web;

import java.time.Instant;

/**
 * 登录成功响应，访问凭证仅在登录响应中返回一次。
 *
 * @param accessToken 原始访问凭证
 * @param expiresAt 访问凭证过期时间
 * @param user 当前用户安全摘要
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public record LoginResponse(String accessToken, Instant expiresAt, UserSummary user) {
}
