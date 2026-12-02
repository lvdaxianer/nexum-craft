package com.nexumcraft.platform.auth.service;

import java.time.Instant;

/**
 * 返回给客户端的验证码挑战，不包含服务端答案。
 *
 * @param captchaId 验证码标识
 * @param imageData 可直接展示的 SVG data URL
 * @param expiresAt 过期时间
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public record CaptchaChallenge(String captchaId, String imageData, Instant expiresAt) {
}
