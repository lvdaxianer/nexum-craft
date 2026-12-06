package com.nexumcraft.platform.workspace.repository;

import static org.assertj.core.api.Assertions.assertThatCode;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * 验证工作区版本和异步同步所需的数据库结构。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class WorkspaceVersionSchemaTest {
    @Autowired
    private JdbcTemplate jdbcTemplate;

    /**
     * 版本、manifest、blob 和 outbox 表必须由 Flyway 创建。
     */
    @Test
    void shouldCreateWorkspaceVersionStorageTables() {
        assertThatCode(() -> assertTablesExist()).doesNotThrowAnyException();
    }

    private void assertTablesExist() {
        jdbcTemplate.queryForObject("SELECT COUNT(*) FROM workspace_versions", Integer.class);
        jdbcTemplate.queryForObject("SELECT COUNT(*) FROM workspace_version_files", Integer.class);
        jdbcTemplate.queryForObject("SELECT COUNT(*) FROM workspace_blob_objects", Integer.class);
        jdbcTemplate.queryForObject("SELECT COUNT(*) FROM workspace_sync_entries", Integer.class);
    }
}
