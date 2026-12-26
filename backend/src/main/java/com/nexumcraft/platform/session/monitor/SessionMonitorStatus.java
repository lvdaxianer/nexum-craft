package com.nexumcraft.platform.session.monitor;

/**
 * 会话监控展示状态及其排序优先级权重。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-26
 */
public enum SessionMonitorStatus {
    /** 等待批准权限。 */
    WAITING_APPROVAL(0),
    /** 等待用户回答问题。 */
    WAITING_QUESTION(1),
    /** 任务运行中。 */
    RUNNING(2),
    /** 任务执行失败。 */
    FAILED(3),
    /** 任务已完成。 */
    COMPLETED(4),
    /** 任务已取消。 */
    CANCELLED(4),
    /** 会话空闲或最近活跃。 */
    IDLE(5);

    private final int priority;

    /**
     * 绑定排序优先级权重。
     *
     * @param priority 权重数值，越小越靠前
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    SessionMonitorStatus(int priority) {
        this.priority = priority;
    }

    /**
     * 返回排序权重。
     *
     * @return 优先级权重
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    public int priority() {
        return priority;
    }
}
