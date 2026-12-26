package com.nexumcraft.platform.session.monitor;

/**
 * Runtime 状态读取失败或超时的内部异常分类（不直接暴露给 HTTP 调用方）。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
public class RuntimeMonitorFetchException extends RuntimeException {
    private final boolean timeout;

    /**
     * 创建带原因链与超时分类的异常。
     *
     * @param message 安全内部说明
     * @param cause 原始异常原因
     * @param timeout 是否超时失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public RuntimeMonitorFetchException(String message, Throwable cause, boolean timeout) {
        super(message, cause);
        this.timeout = timeout;
    }

    /**
     * 判断是否为超时失败。
     *
     * @return 超时返回 true
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public boolean isTimeout() {
        return timeout;
    }
}
