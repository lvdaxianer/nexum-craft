package com.nexumcraft.platform.auth.service;

/**
 * 生成登录验证码文本的策略接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@FunctionalInterface
public interface CaptchaCodeGenerator {
    /**
     * 生成验证码文本。
     *
     * @return 验证码文本
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    String generate();
}
