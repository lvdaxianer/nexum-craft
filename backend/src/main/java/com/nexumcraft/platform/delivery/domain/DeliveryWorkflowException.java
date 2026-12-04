package com.nexumcraft.platform.delivery.domain;

/**
 * 交付状态机拒绝非法转换时抛出的领域异常。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-04
 */
public class DeliveryWorkflowException extends RuntimeException {
    private final String reason;

    public DeliveryWorkflowException(String reason) {
        super(reason);
        this.reason = reason;
    }

    public String getReason() {
        return reason;
    }
}
