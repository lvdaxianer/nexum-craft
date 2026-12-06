package com.nexumcraft.platform.workspace.service;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 工作区版本存储的 GC 配置。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
@ConfigurationProperties(prefix = "nexum.workspace.version")
public class WorkspaceVersionProperties {
    private Duration gcGracePeriod = Duration.ofDays(7);
    private int gcBatchSize = 100;

    /** @return blob GC 宽限期 */
    public Duration getGcGracePeriod() {
        return gcGracePeriod;
    }

    /**
     * 设置 blob GC 宽限期。
     *
     * @param gcGracePeriod 宽限期
     */
    public void setGcGracePeriod(Duration gcGracePeriod) {
        if (gcGracePeriod == null || gcGracePeriod.isNegative()) {
            throw new IllegalArgumentException("gc grace period must not be negative");
        }
        this.gcGracePeriod = gcGracePeriod;
    }

    /** @return 单次 GC 最大处理数量 */
    public int getGcBatchSize() {
        return gcBatchSize;
    }

    /**
     * 设置单次 GC 最大处理数量。
     *
     * @param gcBatchSize 批次大小
     */
    public void setGcBatchSize(int gcBatchSize) {
        if (gcBatchSize < 1) {
            throw new IllegalArgumentException("gc batch size must be positive");
        }
        this.gcBatchSize = gcBatchSize;
    }
}
