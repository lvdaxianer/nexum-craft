package com.nexumcraft.platform.common.logging;

import static org.assertj.core.api.Assertions.assertThat;

import com.nexumcraft.platform.common.config.LoggingArchiveProperties;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 验证日志归档清理只删除结构完整且超过保留期的归档包。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
class LoggingArchiveServiceTest {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd");

    @TempDir
    private Path temporaryDirectory;

    /**
     * 验证损坏归档不会被清理任务误删。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     * @throws IOException 创建测试归档失败
     */
    @Test
    void shouldDeleteOnlyValidExpiredArchives() throws IOException {
        LocalDate oldDate = LocalDate.now(ZoneOffset.UTC).minusDays(10);
        Path validArchive = createArchive(oldDate, true);
        Path invalidArchive = createArchive(oldDate.minusDays(1), false);
        LoggingArchiveProperties properties = new LoggingArchiveProperties();
        properties.setDirectory(temporaryDirectory.toString());
        properties.setTimeZone("UTC");
        properties.setRetentionDays(1);

        LoggingArchiveFileManager fileManager = new LoggingArchiveFileManager(properties);
        new LoggingArchiveService(properties, fileManager).cleanupExpiredArchives();

        assertThat(validArchive).doesNotExist();
        assertThat(invalidArchive).exists();
    }

    /**
     * 创建一个指定日期的测试 zip。
     *
     * @param date 日期
     * @param complete 是否包含完整条目
     * @return 测试归档路径
     * @throws IOException 写入测试归档失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private Path createArchive(LocalDate date, boolean complete) throws IOException {
        Path archive = temporaryDirectory.resolve(date.format(DATE_FORMAT) + ".zip");
        try (ZipOutputStream output = new ZipOutputStream(Files.newOutputStream(archive))) {
            writeEntry(output, "info.log");
            if (complete) {
                writeEntry(output, "error.log");
            }
        }
        return archive;
    }

    /**
     * 写入空测试条目。
     *
     * @param output zip 输出流
     * @param name 条目名称
     * @throws IOException 写入失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private void writeEntry(ZipOutputStream output, String name) throws IOException {
        output.putNextEntry(new ZipEntry(name));
        output.closeEntry();
    }
}
