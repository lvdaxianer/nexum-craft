package com.nexumcraft.platform.auth.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/**
 * 平台登录请求。
 *
 * @param username 登录名
 * @param password 登录密码加密载荷
 * @param captchaId 验证码标识
 * @param captchaCode 验证码文本
 * @param rememberMe 是否在受信任设备上保持七天登录
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public record LoginRequest(
        @NotBlank(message = "用户名不能为空") String username,
        @NotNull(message = "密码加密载荷不能为空") @Valid EncryptedPassword password,
        @NotBlank(message = "验证码标识不能为空") String captchaId,
        @NotBlank(message = "验证码不能为空") String captchaCode,
        boolean rememberMe) {
}
