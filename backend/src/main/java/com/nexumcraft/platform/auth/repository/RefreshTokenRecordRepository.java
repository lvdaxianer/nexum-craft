package com.nexumcraft.platform.auth.repository;

import java.util.UUID;

import com.nexumcraft.platform.auth.domain.RefreshTokenRecord;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

/**
 * 刷新凭证历史数据访问接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public interface RefreshTokenRecordRepository extends JpaRepository<RefreshTokenRecord, UUID> {
    /**
     * 按平台和摘要加锁读取刷新凭证，保证并发刷新只能消费一次。
     *
     * @param platformId 平台标识
     * @param tokenHash 刷新凭证摘要
     * @return 刷新凭证记录
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<RefreshTokenRecord> findByPlatformIdAndTokenHash(String platformId, String tokenHash);
}
