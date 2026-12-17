package com.nexumcraft.platform.auth.service;

import com.nexumcraft.platform.auth.repository.PasswordEncryptionNonceRepository;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 清理已过期的密码加密 nonce，限制短期安全状态的存储增长。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
@Service
public class PasswordEncryptionMaintenanceService {
    private final PasswordEncryptionNonceRepository repository;
    private final Clock clock;

    /**
     * 创建 nonce 清理服务。
     *
     * @param repository nonce 消费记录仓库
     * @param clock 服务端时钟
     */
    public PasswordEncryptionMaintenanceService(
            PasswordEncryptionNonceRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /**
     * 删除已经过期的 nonce。
     *
     * @return 删除记录数
     */
    @Transactional
    public int cleanupExpired() {
        return repository.deleteByExpiresAtBefore(clock.instant());
    }
}
