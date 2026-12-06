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
    private long maxBlobSize = 200L * 1024 * 1024;
    private int maxManifestFiles = 20_000;
    private Duration syncClaimTimeout = Duration.ofMinutes(5);
    private Duration syncInterval = Duration.ofSeconds(30);
    private int maxCount = 5;
    private String onLimit = "manual";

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

    /** @return 单个 blob 最大字节数 */
    public long getMaxBlobSize() {
        return maxBlobSize;
    }

    /**
     * 设置单个 blob 最大字节数。
     *
     * @param maxBlobSize 最大字节数
     */
    public void setMaxBlobSize(long maxBlobSize) {
        if (maxBlobSize < 1) {
            throw new IllegalArgumentException("max blob size must be positive");
        }
        this.maxBlobSize = maxBlobSize;
    }

    /** @return manifest 最大文件数量 */
    public int getMaxManifestFiles() {
        return maxManifestFiles;
    }

    /**
     * 设置 manifest 最大文件数量。
     *
     * @param maxManifestFiles 最大文件数量
     */
    public void setMaxManifestFiles(int maxManifestFiles) {
        if (maxManifestFiles < 1) {
            throw new IllegalArgumentException("max manifest files must be positive");
        }
        this.maxManifestFiles = maxManifestFiles;
    }

    /** @return 同步条目 claim 超时时间 */
    public Duration getSyncClaimTimeout() {
        return syncClaimTimeout;
    }

    /**
     * 设置同步条目 claim 超时时间。
     *
     * @param syncClaimTimeout 超时时间
     */
    public void setSyncClaimTimeout(Duration syncClaimTimeout) {
        if (syncClaimTimeout == null || syncClaimTimeout.isNegative()
                || syncClaimTimeout.isZero()) {
            throw new IllegalArgumentException("sync claim timeout must be positive");
        }
        this.syncClaimTimeout = syncClaimTimeout;
    }

    /** @return 定时同步间隔 */
    public Duration getSyncInterval() {
        return syncInterval;
    }

    /**
     * 设置定时同步间隔。
     *
     * @param syncInterval 同步间隔
     */
    public void setSyncInterval(Duration syncInterval) {
        if (syncInterval == null || syncInterval.isNegative() || syncInterval.isZero()) {
            throw new IllegalArgumentException("sync interval must be positive");
        }
        this.syncInterval = syncInterval;
    }

    /** @return baseline 与 manual 版本总上限 */
    public int getMaxCount() {
        return maxCount;
    }

    /**
     * 设置 baseline 与 manual 版本总上限。
     *
     * @param maxCount 版本上限
     */
    public void setMaxCount(int maxCount) {
        if (maxCount < 1) {
            throw new IllegalArgumentException("version max count must be positive");
        }
        this.maxCount = maxCount;
    }

    /** @return 版本达到上限时的处理策略 */
    public String getOnLimit() {
        return onLimit;
    }

    /**
     * 设置版本达到上限时的处理策略。
     *
     * @param onLimit manual 或 auto-rotate
     */
    public void setOnLimit(String onLimit) {
        if (!"manual".equals(onLimit) && !"auto-rotate".equals(onLimit)) {
            throw new IllegalArgumentException("version on-limit must be manual or auto-rotate");
        }
        this.onLimit = onLimit;
    }
}
