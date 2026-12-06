package com.nexumcraft.platform.auth.repository;

import java.util.UUID;

import com.nexumcraft.platform.auth.domain.LoginCaptcha;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 登录验证码数据访问接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public interface LoginCaptchaRepository extends JpaRepository<LoginCaptcha, UUID> {
    /**
     * 按平台和验证码标识查询记录。
     *
     * @param platformId 平台标识
     * @param captchaId 验证码标识
     * @return 验证码记录
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    Optional<LoginCaptcha> findByPlatformIdAndCaptchaId(String platformId, String captchaId);

    /**
     * 删除已经过期的验证码记录。
     *
     * @param expiresBefore 过期时间边界
     * @return 删除记录数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    int deleteByExpiresAtBefore(Instant expiresBefore);
}
