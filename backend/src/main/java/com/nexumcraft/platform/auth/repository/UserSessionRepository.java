package com.nexumcraft.platform.auth.repository;

import java.util.UUID;

import com.nexumcraft.platform.auth.domain.UserSession;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 用户会话数据访问接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public interface UserSessionRepository extends JpaRepository<UserSession, UUID> {
    /**
     * 按平台和令牌哈希查询会话。
     *
     * @param platformId 平台标识
     * @param tokenHash 令牌哈希
     * @return 会话结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    Optional<UserSession> findByPlatformIdAndTokenHash(String platformId, String tokenHash);

    /**
     * 按平台和会话主键读取会话。
     *
     * @param platformId 平台标识
     * @param id 会话主键
     * @return 会话结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    Optional<UserSession> findByPlatformIdAndId(String platformId, UUID id);

    /**
     * 查询平台范围内指定用户的全部会话。
     *
     * @param platformId 平台标识
     * @param userId 用户主键
     * @return 用户会话
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    List<UserSession> findByPlatformIdAndUserId(String platformId, UUID userId);
}
