package com.nexumcraft.platform.session.monitor;

import java.util.concurrent.CompletableFuture;

/**
 * Runtime Session state 读取网关边界。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
public interface SessionMonitorStateGateway {
    /**
     * 异步非阻塞读取指定 Runtime 会话状态。
     *
     * @param runtimeSessionId Runtime 会话标识（非空）
     * @return 完成时携带非空快照、失败或超时时异常完成的 future
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    CompletableFuture<RuntimeMonitorSnapshot> fetchState(String runtimeSessionId);
}
