package com.nexumcraft.platform.auth.security;

import com.nexumcraft.platform.auth.config.AuthProperties;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * 为登录失败尝试提供进程内、有界的组合键限流。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Component
public class LoginRateLimiter {
    private static final int MAX_TRACKED_KEYS = 10_000;

    private final AuthProperties properties;
    private final Clock clock;
    private final Map<String, AttemptWindow> attempts = new HashMap<>();

    /**
     * 创建登录限流器。
     *
     * @param properties 认证限流配置
     * @param clock UTC 时间来源
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public LoginRateLimiter(AuthProperties properties, Clock clock) {
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * 尝试消耗一次登录失败额度。
     *
     * @param remoteAddress 请求来源地址
     * @param username 登录名
     * @return 是否允许本次尝试
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public synchronized boolean tryAcquire(String remoteAddress, String username) {
        Instant now = clock.instant();
        removeExpired(now);
        String key = key(remoteAddress, username);
        AttemptWindow window = attempts.get(key);
        if (window == null) {
            if (attempts.size() >= MAX_TRACKED_KEYS) {
                return false;
            }
            window = new AttemptWindow(now, 0);
            attempts.put(key, window);
        }
        if (window.count() >= properties.getLoginMaxAttempts()) {
            return false;
        }
        attempts.put(key, new AttemptWindow(window.startedAt(), window.count() + 1));
        return true;
    }

    /**
     * 清理成功登录主体的失败计数。
     *
     * @param remoteAddress 请求来源地址
     * @param username 登录名
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public synchronized void reset(String remoteAddress, String username) {
        attempts.remove(key(remoteAddress, username));
    }

    /**
     * 删除窗口已结束的尝试记录。
     *
     * @param now 当前时间
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private void removeExpired(Instant now) {
        Duration window = properties.getLoginWindow();
        Iterator<Map.Entry<String, AttemptWindow>> iterator = attempts.entrySet().iterator();
        while (iterator.hasNext()) {
            AttemptWindow attempt = iterator.next().getValue();
            if (!attempt.startedAt().plus(window).isAfter(now)) {
                iterator.remove();
            }
        }
    }

    /**
     * 构造不包含密码的限流组合键。
     *
     * @param remoteAddress 请求来源地址
     * @param username 登录名
     * @return 限流组合键
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private String key(String remoteAddress, String username) {
        return String.valueOf(remoteAddress) + '\u0000' + username;
    }

    /**
     * 单个限流窗口的不可变状态。
     *
     * @param startedAt 窗口开始时间
     * @param count 已消耗次数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private record AttemptWindow(Instant startedAt, int count) {
    }
}
