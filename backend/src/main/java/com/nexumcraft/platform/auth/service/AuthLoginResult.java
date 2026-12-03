package com.nexumcraft.platform.auth.service;

import com.nexumcraft.platform.auth.web.LoginResponse;

/**
 * 登录内部结果，刷新令牌只用于写入 HttpOnly Cookie，不进入 JSON 响应。
 *
 * @param response 登录 JSON 响应
 * @param refreshToken 原始刷新令牌
 * @param rememberMe 是否使用持久化 Refresh Cookie
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public record AuthLoginResult(LoginResponse response, String refreshToken, boolean rememberMe) {
}
