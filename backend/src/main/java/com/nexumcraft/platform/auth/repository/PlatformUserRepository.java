package com.nexumcraft.platform.auth.repository;

import com.nexumcraft.platform.auth.domain.PlatformUser;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 平台用户数据访问接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public interface PlatformUserRepository extends JpaRepository<PlatformUser, Long> {
    /**
     * 按平台和登录名查询用户，避免跨平台命中同名账号。
     *
     * @param platformId 平台标识
     * @param username 登录名
     * @return 用户结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    Optional<PlatformUser> findByPlatformIdAndUsername(String platformId, String username);

    /**
     * 按平台和用户主键查询用户，防止跨平台主键引用被错误解析。
     *
     * @param platformId 平台标识
     * @param id 用户主键
     * @return 用户结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    Optional<PlatformUser> findByPlatformIdAndId(String platformId, Long id);
}
