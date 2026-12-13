package com.nexumcraft.platform.skill;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

/**
 * 验证 Skill 全局引用字段能从旧数据库安全迁移。
 *
 * @author lvdaxianer@yeah.net
 */
class SkillGlobalReferenceMigrationTest {
    @Test
    void addsGlobalReferenceFlagWithFalseDefault() throws Exception {
        String url = "jdbc:h2:mem:skill_global_" + UUID.randomUUID()
                + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1";
        Flyway.configure()
                .dataSource(url, "sa", "")
                .locations("classpath:db/migration", "classpath:db/migration-h2")
                .load()
                .migrate();

        try (Connection connection = DriverManager.getConnection(url, "sa", "");
             ResultSet columns = connection.getMetaData().getColumns(null, null,
                     "SKILL_RESOURCES", "GLOBAL_REFERENCED")) {
            assertThat(columns.next()).isTrue();
            assertThat(columns.getInt("NULLABLE")).isZero();
            assertThat(columns.getString("COLUMN_DEF")).containsIgnoringCase("false");
        }
    }
}
