package com.nexumcraft.platform.auth.web;

import com.nexumcraft.platform.auth.service.CaptchaChallenge;
import java.time.Instant;

/**
 * 登录验证码接口响应。
 *
 * @param captchaId 验证码标识
 * @param imageData 可直接展示的 SVG data URL
 * @param expiresAt 过期时间
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public record CaptchaResponse(String captchaId, String imageData, Instant expiresAt) {
    /**
     * 从验证码挑战转换为 HTTP 响应。
     *
     * @param challenge 验证码挑战
     * @return 验证码响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public static CaptchaResponse from(CaptchaChallenge challenge) {
        return new CaptchaResponse(
                challenge.captchaId(), challenge.imageData(), challenge.expiresAt());
    }
}
