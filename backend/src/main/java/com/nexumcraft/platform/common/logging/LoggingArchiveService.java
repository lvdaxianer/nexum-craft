package com.nexumcraft.platform.common.logging;

import com.nexumcraft.platform.common.config.LoggingArchiveProperties;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.ZoneId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 协调日志维护锁、归档日期和清理截止日期。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Component
public class LoggingArchiveService {
    private static final Logger LOG = LoggerFactory.getLogger(LoggingArchiveService.class);
    private final LoggingArchiveProperties properties;
    private final LoggingArchiveFileManager fileManager;

    /**
     * 创建日志归档服务。
     *
     * @param properties 日志维护配置
     * @param fileManager 日志文件管理器
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public LoggingArchiveService(
            LoggingArchiveProperties properties, LoggingArchiveFileManager fileManager) {
        this.properties = properties;
        this.fileManager = fileManager;
    }

    /**
     * 归档上一个自然日的 info/error 日志。
     *
     * @throws IOException 归档文件读写失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void archivePreviousDay() throws IOException {
        executeLocked(() -> fileManager.archive(previousDay()));
    }

    /**
     * 清理已通过校验且超过保留期的归档包。
     *
     * @throws IOException 目录或归档文件读写失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void cleanupExpiredArchives() throws IOException {
        LocalDate cutoff = currentDate().minusDays(properties.getRetentionDays() - 1L);
        executeLocked(() -> fileManager.cleanup(cutoff));
    }

    /**
     * 在维护锁内执行一个文件操作。
     *
     * @param task 维护操作
     * @throws IOException 文件锁或维护操作失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private void executeLocked(IoTask task) throws IOException {
        Path directory = fileManager.archiveDirectory();
        Files.createDirectories(directory);
        Path lockPath = directory.resolve(".maintenance.lock");
        try (FileChannel channel = FileChannel.open(lockPath, StandardOpenOption.CREATE,
                StandardOpenOption.WRITE); FileLock lock = channel.tryLock()) {
            if (lock != null) {
                task.run();
            } else {
                LOG.warn("[日志维护] maintenance lock is held by another instance");
            }
        }
    }

    /**
     * 返回当前维护时区的日期。
     *
     * @return 当前日期
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private LocalDate currentDate() {
        return LocalDate.now(ZoneId.of(properties.getTimeZone()));
    }

    /**
     * 返回上一个自然日。
     *
     * @return 上一个自然日
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private LocalDate previousDay() {
        return currentDate().minusDays(1);
    }

    /**
     * 可抛出 IO 异常的维护操作。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @FunctionalInterface
    private interface IoTask {
        /**
         * 执行维护操作。
         *
         * @throws IOException 操作失败
         * @author lvdaxianer@yeah.net
         * @date 2026-12-02
         */
        void run() throws IOException;
    }
}
