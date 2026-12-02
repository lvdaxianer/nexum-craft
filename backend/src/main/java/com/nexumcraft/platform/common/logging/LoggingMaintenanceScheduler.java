package com.nexumcraft.platform.common.logging;

import com.nexumcraft.platform.common.web.TraceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 按配置触发日志归档和清理，并为无入站请求的任务建立 traceId。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Component
@ConditionalOnProperty(prefix = "logging.archive", name = "enabled", havingValue = "true")
public class LoggingMaintenanceScheduler {
    private static final Logger LOG = LoggerFactory.getLogger(LoggingMaintenanceScheduler.class);
    private final LoggingArchiveService archiveService;

    /**
     * 创建日志维护调度器。
     *
     * @param archiveService 日志归档服务
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public LoggingMaintenanceScheduler(LoggingArchiveService archiveService) {
        this.archiveService = archiveService;
    }

    /**
     * 归档上一个自然日的日志。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Scheduled(cron = "${logging.archive.archive-cron}")
    public void archivePreviousDay() {
        runWithTrace("archive", archiveService::archivePreviousDay);
    }

    /**
     * 清理过期归档。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Scheduled(cron = "${logging.archive.cleanup-cron}")
    public void cleanupExpiredArchives() {
        runWithTrace("cleanup", archiveService::cleanupExpiredArchives);
    }

    /**
     * 执行一个带 traceId 的维护任务并统一记录失败堆栈。
     *
     * @param operation 操作名称
     * @param task 维护任务
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private void runWithTrace(String operation, IoTask task) {
        TraceContext.bind(TraceContext.resolve(null));
        try {
            task.run();
        } catch (Exception exception) {
            LOG.error("[日志维护] operation={} failed", operation, exception);
        } finally {
            TraceContext.clear();
        }
    }

    /**
     * 可抛出 IO 异常的维护任务。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @FunctionalInterface
    private interface IoTask {
        /**
         * 执行维护任务。
         *
         * @throws Exception 维护失败
         * @author lvdaxianer@yeah.net
         * @date 2026-12-02
         */
        void run() throws Exception;
    }
}
