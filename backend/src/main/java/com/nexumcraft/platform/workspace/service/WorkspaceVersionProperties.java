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
    private Duration gcInitialDelay = Duration.ofHours(1);
    private Duration gcInterval = Duration.ofHours(1);
    private long maxBlobSize = 200L * 1024 * 1024;
    private int maxManifestFiles = 20_000;
    private Duration syncClaimTimeout = Duration.ofMinutes(5);
    private Duration syncInterval = Duration.ofSeconds(60);
    private int maxCount = 5;
    private int maxRawMaterialFiles = 20_000;
    private String onLimit = "manual";
    private boolean startupRecoveryCheckEnabled = true;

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

    /** @return GC 首次执行延迟 */
    public Duration getGcInitialDelay() {
        return gcInitialDelay;
    }

    /**
     * 设置 GC 首次执行延迟。
     *
     * @param gcInitialDelay 首次执行延迟
     */
    public void setGcInitialDelay(Duration gcInitialDelay) {
        if (gcInitialDelay == null || gcInitialDelay.isNegative()) {
            throw new IllegalArgumentException("gc initial delay must not be negative");
        }
        this.gcInitialDelay = gcInitialDelay;
    }

    /** @return GC 定时执行间隔 */
    public Duration getGcInterval() {
        return gcInterval;
    }

    /**
     * 设置 GC 定时执行间隔。
     *
     * @param gcInterval 执行间隔
     */
    public void setGcInterval(Duration gcInterval) {
        if (gcInterval == null || gcInterval.isNegative() || gcInterval.isZero()) {
            throw new IllegalArgumentException("gc interval must be positive");
        }
        this.gcInterval = gcInterval;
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

    /**
     * 返回 raw 资料清单最大文件数。
     *
     * @return 最大文件数
     */
    public int getMaxRawMaterialFiles() {
        return maxRawMaterialFiles;
    }

    /**
     * 设置 raw 资料清单最大文件数。
     *
     * @param maxRawMaterialFiles 最大文件数
     */
    public void setMaxRawMaterialFiles(int maxRawMaterialFiles) {
        if (maxRawMaterialFiles < 1) {
            throw new IllegalArgumentException("raw material file limit must be positive");
        }
        this.maxRawMaterialFiles = maxRawMaterialFiles;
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

    /** @return 是否启用启动恢复检查 */
    public boolean isStartupRecoveryCheckEnabled() {
        return startupRecoveryCheckEnabled;
    }

    /**
     * 设置是否启用启动恢复检查。
     *
     * @param startupRecoveryCheckEnabled 开关
     */
    public void setStartupRecoveryCheckEnabled(boolean startupRecoveryCheckEnabled) {
        this.startupRecoveryCheckEnabled = startupRecoveryCheckEnabled;
    }
}
