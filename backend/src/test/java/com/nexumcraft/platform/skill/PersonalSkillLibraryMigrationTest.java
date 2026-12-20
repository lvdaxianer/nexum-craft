package com.nexumcraft.platform.skill;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

/** 验证个人 Skill 归属字段和用户绑定表已纳入数据库迁移。 */
class PersonalSkillLibraryMigrationTest {
    /** 个人 Skill 迁移必须创建 UUID 归属字段及用户绑定唯一约束。 */
    @Test
    void shouldCreatePersonalSkillOwnershipSchema() throws Exception {
        String url = "jdbc:h2:mem:personal_skill_"
                + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1";
        Flyway.configure()
                .dataSource(url, "sa", "")
                .locations("classpath:db/migration", "classpath:db/migration-h2")
                .load()
                .migrate();

        try (Connection connection = DriverManager.getConnection(url, "sa", "")) {
            assertThat(columnType(connection, "skill_resources", "owner_id"))
                    .isEqualToIgnoringCase("UUID");
            assertThat(tableExists(connection, "skill_user_library")).isTrue();
            assertThat(uniqueConstraintExists(connection, "uk_skill_user_library_resource"))
                    .isTrue();
        }
    }

    private String columnType(Connection connection, String table, String column)
            throws SQLException {
        try (ResultSet result = connection.getMetaData().getColumns(
                null, null, table.toUpperCase(), column.toUpperCase())) {
            assertThat(result.next()).isTrue();
            return result.getString("TYPE_NAME");
        }
    }

    private boolean tableExists(Connection connection, String table) throws SQLException {
        try (ResultSet result = connection.getMetaData().getTables(
                null, null, table.toUpperCase(), null)) {
            return result.next();
        }
    }

    private boolean uniqueConstraintExists(Connection connection, String constraint)
            throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "select count(*) from information_schema.table_constraints "
                             + "where constraint_name = '" + constraint.toUpperCase() + "'")) {
            result.next();
            return result.getInt(1) == 1;
        }
    }
}
