package com.nexumcraft.platform.delivery.domain;

import java.util.Arrays;

/**
 * 交付 POC 的固定阶段顺序。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-04
 */
public enum DeliveryStage {
    REQUIREMENT("requirement", 0),
    PRD("prd", 1),
    OPENSPEC("openspec", 2),
    DEVELOPMENT("development", 3),
    TESTING("testing", 4),
    DEPLOYMENT("deployment", 5);

    private final String value;
    private final int order;

    DeliveryStage(String value, int order) {
        this.value = value;
        this.order = order;
    }

    public String value() {
        return value;
    }

    public int order() {
        return order;
    }

    public static DeliveryStage fromValue(String value) {
        return Arrays.stream(values())
                .filter(stage -> stage.value.equalsIgnoreCase(value))
                .findFirst()
                .orElseThrow(() -> new DeliveryWorkflowException("未知交付阶段"));
    }
}
