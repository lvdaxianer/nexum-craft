package com.nexumcraft.platform.common.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * 日志归档与清理的受控配置。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Validated
@ConfigurationProperties(prefix = "logging.archive")
public class LoggingArchiveProperties {
    private static final int DEFAULT_RETENTION_DAYS = 7;
    private boolean enabled;
    @NotBlank
    private String directory = "./runtime/logs/archive";
    @NotBlank
    private String timeZone = "Asia/Shanghai";
    @NotBlank
    private String archiveCron = "0 5 0 * * *";
    @NotBlank
    private String cleanupCron = "0 20 0 * * *";
    @Min(1)
    private int retentionDays = DEFAULT_RETENTION_DAYS;

    /**
     * 返回是否启用维护任务。
     *
     * @return 是否启用
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public boolean isEnabled() {
        return enabled;
    }

    /**
     * 设置是否启用维护任务。
     *
     * @param enabled 是否启用
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * 返回归档目录。
     *
     * @return 归档目录
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getDirectory() {
        return directory;
    }

    /**
     * 设置归档目录。
     *
     * @param directory 归档目录
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void setDirectory(String directory) {
        this.directory = directory;
    }

    /**
     * 返回维护时区。
     *
     * @return 时区标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getTimeZone() {
        return timeZone;
    }

    /**
     * 设置维护时区。
     *
     * @param timeZone 时区标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
    }

    /**
     * 返回归档 cron 表达式。
     *
     * @return cron 表达式
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getArchiveCron() {
        return archiveCron;
    }

    /**
     * 设置归档 cron 表达式。
     *
     * @param archiveCron cron 表达式
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void setArchiveCron(String archiveCron) {
        this.archiveCron = archiveCron;
    }

    /**
     * 返回清理 cron 表达式。
     *
     * @return cron 表达式
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getCleanupCron() {
        return cleanupCron;
    }

    /**
     * 设置清理 cron 表达式。
     *
     * @param cleanupCron cron 表达式
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void setCleanupCron(String cleanupCron) {
        this.cleanupCron = cleanupCron;
    }

    /**
     * 返回归档保留天数。
     *
     * @return 保留天数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public int getRetentionDays() {
        return retentionDays;
    }

    /**
     * 设置归档保留天数。
     *
     * @param retentionDays 保留天数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void setRetentionDays(int retentionDays) {
        this.retentionDays = retentionDays;
    }
}
