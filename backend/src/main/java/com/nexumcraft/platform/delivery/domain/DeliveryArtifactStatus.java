package com.nexumcraft.platform.delivery.domain;

/**
 * 交付制品状态。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-04
 */
public enum DeliveryArtifactStatus {
    NOT_GENERATED,
    GENERATING,
    PENDING_REVIEW,
    APPROVED,
    REJECTED
}
