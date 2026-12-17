package com.nexumcraft.platform.auth.repository;

import com.nexumcraft.platform.auth.domain.PasswordEncryptionNonce;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 密码加密 nonce 消费记录数据访问接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
public interface PasswordEncryptionNonceRepository
        extends JpaRepository<PasswordEncryptionNonce, String> {
    /**
     * 删除已过期的 nonce 消费记录。
     *
     * @param expiresBefore 过期边界
     * @return 删除记录数
     */
    int deleteByExpiresAtBefore(Instant expiresBefore);
}
