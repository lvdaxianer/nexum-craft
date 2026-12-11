package com.nexumcraft.platform.scenario.repository;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * 验证场景模板版本和项目快照版本字段由 V29 提供。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ScenarioTemplateVersionSchemaTest {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void shouldCreateImmutableTemplateVersionTables() {
        assertThat(tableExists("scenario_template_versions")).isTrue();
        assertThat(tableExists("scenario_template_version_skills")).isTrue();
        assertThat(columnExists("scenario_template_versions", "template_id")).isTrue();
        assertThat(columnExists("scenario_template_versions", "version")).isTrue();
        assertThat(columnExists("scenario_template_versions", "content_hash")).isTrue();
        assertThat(columnExists("project_template_snapshots", "source_template_version")).isTrue();
    }

    private boolean tableExists(String tableName) {
        Integer count = jdbcTemplate.queryForObject(
                "select count(*) from information_schema.tables "
                        + "where lower(table_name) = lower(?)",
                Integer.class, tableName);
        return count != null && count == 1;
    }

    private boolean columnExists(String tableName, String columnName) {
        Integer count = jdbcTemplate.queryForObject(
                "select count(*) from information_schema.columns "
                        + "where lower(table_name) = lower(?) and lower(column_name) = lower(?)",
                Integer.class, tableName, columnName);
        return count != null && count == 1;
    }
}
