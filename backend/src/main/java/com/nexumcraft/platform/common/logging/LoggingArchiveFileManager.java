package com.nexumcraft.platform.common.logging;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.core.Appender;
import ch.qos.logback.core.rolling.RollingFileAppender;
import com.nexumcraft.platform.common.config.LoggingArchiveProperties;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 管理 Logback 文件滚动、固定结构 ZIP 归档和归档安全校验。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Component
public class LoggingArchiveFileManager {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final Set<String> REQUIRED_ENTRIES = Set.of("info.log", "error.log");
    private static final String INFO_APPENDER = "INFO_FILE";
    private static final String ERROR_APPENDER = "ERROR_FILE";
    private static final String INFO_LOG_NAME = "info";
    private static final String ERROR_LOG_NAME = "error";
    private final LoggingArchiveProperties properties;

    /**
     * 创建日志文件管理器。
     *
     * @param properties 日志维护配置
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public LoggingArchiveFileManager(LoggingArchiveProperties properties) {
        this.properties = properties;
    }

    /**
     * 返回归档目录，供维护锁限定目录边界。
     *
     * @return 规范化归档目录
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public Path archiveDirectory() {
        return Path.of(properties.getDirectory()).toAbsolutePath().normalize();
    }

    /**
     * 归档指定日期并在成功提交后删除已滚动源文件。
     *
     * @param date 归档日期
     * @throws IOException 归档失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void archive(LocalDate date) throws IOException {
        rolloverAppenders();
        Path target = archiveDirectory().resolve(date.format(DATE_FORMAT) + ".zip");
        if (Files.exists(target) && isValidArchive(target)) {
            return;
        }
        rejectInvalidExistingArchive(target);
        Path temporary = temporaryArchive(target);
        try {
            writeArchive(temporary, date);
            commitArchive(temporary, target);
            deleteRolledSources(date);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /**
     * 清理已通过校验且早于截止日期的归档包。
     *
     * @param cutoff 保留截止日期
     * @throws IOException 目录遍历失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void cleanup(LocalDate cutoff) throws IOException {
        try (DirectoryStream<Path> paths = Files.newDirectoryStream(archiveDirectory())) {
            for (Path path : paths) {
                deleteIfExpired(path, cutoff);
            }
        }
    }

    /**
     * 触发两个文件 appender 滚动，使前一日文件关闭后再归档。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private void rolloverAppenders() {
        rolloverAppender(INFO_APPENDER);
        rolloverAppender(ERROR_APPENDER);
    }

    /**
     * 滚动指定名称的 Logback 文件 appender。
     *
     * @param appenderName appender 名称
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private void rolloverAppender(String appenderName) {
        Logger rootLogger = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
        Appender<?> appender = rootLogger.getAppender(appenderName);
        if (appender instanceof RollingFileAppender<?> rollingAppender) {
            rollingAppender.rollover();
        }
    }

    /**
     * 写入固定结构的 ZIP 临时文件并立即校验。
     *
     * @param temporary 临时 ZIP 路径
     * @param date 归档日期
     * @throws IOException 写入或校验失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private void writeArchive(Path temporary, LocalDate date) throws IOException {
        try (ZipOutputStream output = new ZipOutputStream(Files.newOutputStream(temporary))) {
            writeEntry(output, "info.log", rolledLog(date, INFO_LOG_NAME));
            writeEntry(output, "error.log", rolledLog(date, ERROR_LOG_NAME));
        }
        if (!isValidArchive(temporary)) {
            throw new IOException("log archive validation failed");
        }
    }

    /**
     * 将滚动日志写入 ZIP 条目，缺失日志以空条目表示。
     *
     * @param output ZIP 输出流
     * @param entryName 条目名称
     * @param source 源日志路径
     * @throws IOException 写入失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private void writeEntry(ZipOutputStream output, String entryName, Path source) throws IOException {
        output.putNextEntry(new ZipEntry(entryName));
        if (Files.exists(source)) {
            Files.copy(source, output);
        }
        output.closeEntry();
    }

    /**
     * 使用原子移动提交归档包。
     *
     * @param temporary 临时 ZIP
     * @param target 最终 ZIP
     * @throws IOException 提交失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private void commitArchive(Path temporary, Path target) throws IOException {
        try {
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            throw new IOException("atomic log archive commit is unavailable", exception);
        }
    }

    /**
     * 删除已成功归档的滚动源文件。
     *
     * @param date 归档日期
     * @throws IOException 删除失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private void deleteRolledSources(LocalDate date) throws IOException {
        Files.deleteIfExists(rolledLog(date, INFO_LOG_NAME));
        Files.deleteIfExists(rolledLog(date, ERROR_LOG_NAME));
    }

    /**
     * 在归档通过校验且早于截止日期时删除文件。
     *
     * @param path 候选归档
     * @param cutoff 保留截止日期
     * @throws IOException 校验或删除失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private void deleteIfExpired(Path path, LocalDate cutoff) throws IOException {
        Optional<LocalDate> date = parseArchiveDate(path);
        if (date.isPresent() && date.get().isBefore(cutoff) && isValidArchive(path)) {
            Files.deleteIfExists(path);
        }
    }

    /**
     * 校验归档包只包含固定的两个安全条目。
     *
     * @param archive 归档路径
     * @return 是否有效
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private boolean isValidArchive(Path archive) {
        try (ZipFile zipFile = new ZipFile(archive.toFile())) {
            List<String> entryNames = zipFile.stream().map(ZipEntry::getName).toList();
            return entryNames.size() == REQUIRED_ENTRIES.size()
                    && Set.copyOf(entryNames).equals(REQUIRED_ENTRIES);
        } catch (IOException exception) {
            return false;
        }
    }

    /**
     * 拒绝覆盖已存在但损坏的归档包。
     *
     * @param target 最终归档路径
     * @throws IOException 归档损坏
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private void rejectInvalidExistingArchive(Path target) throws IOException {
        if (Files.exists(target)) {
            throw new IOException("existing log archive is invalid");
        }
    }

    /**
     * 创建不会与最终命名规则冲突的临时路径。
     *
     * @param target 最终归档路径
     * @return 临时归档路径
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private Path temporaryArchive(Path target) {
        return target.resolveSibling(target.getFileName() + ".tmp-" + UUID.randomUUID());
    }

    /**
     * 返回指定日期的滚动日志路径。
     *
     * @param date 日期
     * @param name 日志流名称
     * @return 滚动日志路径
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private Path rolledLog(LocalDate date, String name) {
        return archiveDirectory().resolve(name + "-" + date.format(DATE_FORMAT) + ".log");
    }

    /**
     * 解析严格格式的归档文件名。
     *
     * @param path 候选路径
     * @return 日期，名称不合法时为空
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private Optional<LocalDate> parseArchiveDate(Path path) {
        String fileName = path.getFileName().toString();
        if (!fileName.matches("\\d{8}\\.zip")) {
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDate.parse(fileName.substring(0, 8), DATE_FORMAT));
        } catch (DateTimeParseException exception) {
            return Optional.empty();
        }
    }
}
