package com.nexumcraft.platform.query;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * 验证全仓库列表查询边界清单持续覆盖已发现的逐条查询和无界读取入口。
 *
 * @author lvdaxianer@yeah.net
 */
class QueryBoundaryInventoryTest {
    private static final String INVENTORY_RESOURCE = "/query-boundary-inventory.tsv";
    private static final String SEPARATOR = "\\|";
    private static final int INVENTORY_COLUMN_COUNT = 4;

    /**
     * 验证所有已审计的列表入口都登记在持久化清单中。
     *
     * @throws IOException 清单资源读取失败
     */
    @Test
    void shouldKeepAuditedListMethodsRegistered() throws IOException {
        List<QueryBoundaryEntry> entries = loadEntries();

        assertThat(entries)
                .extracting(QueryBoundaryEntry::key)
                .containsExactlyInAnyOrder(
                        "workspace.list",
                        "session.list",
                        "prompt.list",
                        "scenario-template.list",
                        "dashboard.projects",
                        "dashboard.activities",
                        "project-material.searchForAi",
                        "workspace-version.manifest",
                        "workspace-version.list",
                        "workspace-diff.list",
                        "workspace-material.list",
                        "prompt.options",
                        "scenario-template.options",
                        "workspace-snapshot.list",
                        "skill.options",
                        "git-credential.list",
                        "conversation-tag.list",
                        "project.options",
                        "personal-skill.list",
                        "workspace-sync.status",
                        "organization.departments",
                        "coding.workspace",
                        "session-binding.repositories");
    }

    /**
     * 验证清单中的当前问题标记仍能在对应源文件中定位，防止清单静默失效。
     *
     * @throws IOException 源文件或清单资源读取失败
     */
    @Test
    void shouldLocateKnownQueryBoundaryFindings() throws IOException {
        for (QueryBoundaryEntry entry : loadEntries()) {
            String source = Files.readString(sourceFile(entry), StandardCharsets.UTF_8);

            assertThat(source)
                    .as("查询边界清单条目 %s 的方法标记已变化", entry.key())
                    .contains(entry.methodMarker());
            assertThat(source)
                    .as("查询边界清单条目 %s 的问题标记已变化", entry.key())
                    .contains(entry.findingMarker());
        }
    }

    /**
     * 兼容从 backend 目录或仓库根目录运行 Maven 测试时的源文件路径。
     *
     * @param entry 查询边界条目
     * @return 可读取的源文件路径
     */
    private Path sourceFile(QueryBoundaryEntry entry) {
        return Stream.of(
                        Path.of(entry.sourcePath()),
                        Path.of("backend").resolve(entry.sourcePath()))
                .filter(Files::isRegularFile)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "查询边界源文件不存在: " + entry.sourcePath()));
    }

    /**
     * 读取并解析查询边界清单。
     *
     * @return 已登记的查询边界条目
     * @throws IOException 清单资源读取失败
     */
    private List<QueryBoundaryEntry> loadEntries() throws IOException {
        try (InputStream input = Objects.requireNonNull(
                getClass().getResourceAsStream(INVENTORY_RESOURCE),
                "查询边界清单资源不存在")) {
            try (Stream<String> lines = new String(input.readAllBytes(), StandardCharsets.UTF_8)
                    .lines()) {
                return lines
                        .filter(line -> !line.isBlank())
                        .filter(line -> !line.startsWith("#"))
                        .map(this::parseEntry)
                        .toList();
            }
        }
    }

    /**
     * 将一行清单内容解析为查询边界条目。
     *
     * @param line 清单行
     * @return 解析后的条目
     */
    private QueryBoundaryEntry parseEntry(String line) {
        String[] columns = line.split(SEPARATOR, -1);
        assertThat(columns)
                .as("查询边界清单行必须包含四列: %s", line)
                .hasSize(INVENTORY_COLUMN_COUNT);
        return new QueryBoundaryEntry(columns[0], columns[1], columns[2], columns[3]);
    }

    /**
     * 查询边界清单条目。
     *
     * @param key 稳定条目标识
     * @param sourcePath 源文件路径
     * @param methodMarker 列表入口标记
     * @param findingMarker 已知问题标记
     * @author lvdaxianer@yeah.net
     */
    private record QueryBoundaryEntry(
            String key,
            String sourcePath,
            String methodMarker,
            String findingMarker) {
    }
}
