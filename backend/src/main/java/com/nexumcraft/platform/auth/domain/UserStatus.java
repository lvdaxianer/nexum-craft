package com.nexumcraft.platform.auth.domain;

/**
 * 平台用户状态。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public enum UserStatus {
    /** 可登录并使用平台。 */
    ENABLED,
    /** 已被管理员停用。 */
    DISABLED
}
