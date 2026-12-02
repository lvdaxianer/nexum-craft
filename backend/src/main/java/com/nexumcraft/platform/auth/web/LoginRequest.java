package com.nexumcraft.platform.auth.web;

import jakarta.validation.constraints.NotBlank;

/**
 * 平台登录请求。
 *
 * @param username 登录名
 * @param password 登录密码
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public record LoginRequest(
        @NotBlank(message = "用户名不能为空") String username,
        @NotBlank(message = "密码不能为空") String password) {
}
