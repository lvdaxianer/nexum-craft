package com.nexumcraft.platform.auth.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 定期清理密码加密 nonce。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
@Component
public class PasswordEncryptionMaintenanceScheduler {
    private final PasswordEncryptionMaintenanceService maintenanceService;

    /**
     * 创建 nonce 清理调度器。
     *
     * @param maintenanceService nonce 清理服务
     */
    public PasswordEncryptionMaintenanceScheduler(
            PasswordEncryptionMaintenanceService maintenanceService) {
        this.maintenanceService = maintenanceService;
    }

    /**
     * 按配置间隔清理过期 nonce。
     */
    @Scheduled(fixedDelayString = "${nexum.auth.password-encryption-cleanup-interval}")
    public void cleanupExpired() {
        maintenanceService.cleanupExpired();
    }
}
