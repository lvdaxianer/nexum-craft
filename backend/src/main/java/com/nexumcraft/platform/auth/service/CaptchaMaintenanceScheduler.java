package com.nexumcraft.platform.auth.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 定期清理过期登录验证码。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Component
public class CaptchaMaintenanceScheduler {
    private final CaptchaService captchaService;

    /**
     * 创建验证码清理调度器。
     *
     * @param captchaService 验证码服务
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public CaptchaMaintenanceScheduler(CaptchaService captchaService) {
        this.captchaService = captchaService;
    }

    /**
     * 按配置间隔清理过期验证码。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Scheduled(fixedDelayString = "${nexum.auth.captcha-cleanup-interval}")
    public void cleanupExpired() {
        captchaService.cleanupExpired();
    }
}
