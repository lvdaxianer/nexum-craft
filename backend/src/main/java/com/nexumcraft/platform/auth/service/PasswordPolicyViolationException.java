package com.nexumcraft.platform.auth.service;

/**
 * 密码不符合平台安全策略时抛出的内部异常。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public class PasswordPolicyViolationException extends RuntimeException {
    /**
     * 创建密码策略异常。
     *
     * @param message 内部诊断信息，不应包含原始密码
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public PasswordPolicyViolationException(String message) {
        super(message);
    }
}
