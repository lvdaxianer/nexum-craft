package com.nexumcraft.platform.session.monitor;

import java.time.Duration;

/**
 * Runtime 状态网关地址、超时、并发与慢调用阈值配置。
 *
 * @param baseUrl Runtime 服务基础地址
 * @param token Runtime 访问令牌（仅服务端持有，不写日志）
 * @param requestTimeout 单次 HTTP 请求超时
 * @param overallTimeout 单次异步调用整体超时
 * @param maxConcurrentCalls 并发在途请求上限
 * @param slowCallThresholdMs 慢调用告警阈值毫秒
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
public record SessionMonitorGatewayConfig(
        String baseUrl,
        String token,
        Duration requestTimeout,
        Duration overallTimeout,
        int maxConcurrentCalls,
        long slowCallThresholdMs) {
    /**
     * 覆盖默认 toString 以防令牌被对象打印泄露。
     *
     * @return 脱敏配置描述
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Override
    public String toString() {
        return "SessionMonitorGatewayConfig[baseUrl=" + baseUrl + ", token=***, requestTimeout="
                + requestTimeout + ", overallTimeout=" + overallTimeout + "]";
    }
}
