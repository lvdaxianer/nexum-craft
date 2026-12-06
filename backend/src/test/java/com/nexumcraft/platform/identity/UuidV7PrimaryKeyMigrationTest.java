package com.nexumcraft.platform.identity;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;

/** 验证历史 BIGINT 主键及跨域关联在 V21 后仍保持可追溯。 */
class UuidV7PrimaryKeyMigrationTest {
    @Test
    void preservesLinkedLegacyRowsAcrossUuidMigration() throws Exception {
        String databaseName = "uuidv7_migration_" + UUID.randomUUID().toString().replace("-", "");
        String url = "jdbc:h2:mem:" + databaseName + ";MODE=PostgreSQL;DB_CLOSE_DELAY=-1";

        Flyway.configure()
                .dataSource(url, "sa", "")
                .locations("classpath:db/migration")
                .target("20")
                .load()
                .migrate();
        try (Connection connection = DriverManager.getConnection(url, "sa", "")) {
            seedLegacyRows(connection);
        }

        Flyway.configure()
                .dataSource(url, "sa", "")
                .locations("classpath:db/migration")
                .load()
                .migrate();

        try (Connection connection = DriverManager.getConnection(url, "sa", "")) {
            assertThat(count(connection, "select count(*) from departments")).isEqualTo(1);
            assertThat(count(connection, "select count(*) from projects")).isEqualTo(1);
            assertThat(count(connection, "select count(*) from workspaces")).isEqualTo(1);
            assertThat(count(connection, "select count(*) from delivery_artifacts")).isEqualTo(1);
            assertThat(count(connection, "select count(*) from nexum_session_bindings")).isEqualTo(1);
            assertThat(count(connection, "select count(*) from projects p "
                    + "join model_configurations m on m.id = p.text_model_id "
                    + "join workspaces w on w.project_id = p.id "
                    + "join nexum_session_bindings b on b.workspace_id = w.id "
                    + "where m.model_identifier = 'text-model'"))
                    .isEqualTo(1);
            assertThat(count(connection, "select count(*) from delivery_artifacts a "
                    + "join delivery_rounds r on r.id = a.round_id "
                    + "join delivery_idempotency_records i on i.round_id = r.id"))
                    .isEqualTo(1);
            assertThat(columnType(connection, "projects", "id")).isEqualToIgnoringCase("UUID");
            assertThat(columnType(connection, "workspaces", "project_id")).isEqualToIgnoringCase("UUID");
            assertThat(columnType(connection, "nexum_session_bindings", "session_id"))
                    .isEqualToIgnoringCase("CHARACTER VARYING");
        }
    }

    private void seedLegacyRows(Connection connection) throws SQLException {
        execute(connection, "insert into departments "
                + "(id, platform_id, name, sort_order, created_at, updated_at) "
                + "values (1, 'migration-test', 'Engineering', 0, current_timestamp, current_timestamp)");
        execute(connection, "insert into platform_users "
                + "(id, platform_id, username, password_hash, display_name, department_id, status, "
                + "created_at, updated_at) values (1, 'migration-test', 'admin', 'hash', 'Admin', 1, "
                + "'ENABLED', current_timestamp, current_timestamp)");
        execute(connection, "insert into model_configurations "
                + "(id, platform_id, name, provider, model_identifier, model_type, context_window, "
                + "capabilities_json, description, enabled, is_default, version, created_at, updated_at) "
                + "values (1, 'migration-test', 'Text', 'OPENAI_COMPATIBLE_GATEWAY', 'text-model', "
                + "'TEXT_GENERATION', 4096, '{}', 'text', true, true, 0, current_timestamp, current_timestamp)");
        execute(connection, "insert into model_configurations "
                + "(id, platform_id, name, provider, model_identifier, model_type, context_window, "
                + "capabilities_json, description, enabled, is_default, version, created_at, updated_at) "
                + "values (2, 'migration-test', 'Vision', 'OPENAI_COMPATIBLE_GATEWAY', 'vision-model', "
                + "'MULTIMODAL', 4096, '{}', 'vision', true, false, 0, current_timestamp, current_timestamp)");
        execute(connection, "insert into projects "
                + "(id, platform_id, name, description, project_type, source, text_model_id, "
                + "multimodal_model_id, scenario_key, created_at, updated_at) values (1, 'migration-test', 'Project', "
                + "'legacy project', 'BLANK', 'blank', 1, 2, 'DELIVERY', current_timestamp, current_timestamp)");
        execute(connection, "insert into workspaces "
                + "(id, platform_id, project_id, name, workspace_type, branch, root_path, tags, status, "
                + "created_at, updated_at) values (1, 'migration-test', 1, 'Workspace', 'BLANK', 'main', "
                + "'/tmp/workspace', '{}', 'READY', current_timestamp, current_timestamp)");
        execute(connection, "insert into delivery_materials "
                + "(id, platform_id, workspace_id, title, content, created_at, updated_at) values "
                + "(1, 'migration-test', '1', 'Requirement', 'legacy requirement', current_timestamp, current_timestamp)");
        execute(connection, "insert into delivery_rounds "
                + "(id, platform_id, workspace_id, material_id, current_stage, version, created_at, updated_at) "
                + "values (1, 'migration-test', '1', 1, 'REQUIREMENT', 0, current_timestamp, current_timestamp)");
        execute(connection, "insert into delivery_artifacts "
                + "(id, platform_id, round_id, stage, version, status, content, reviewed_by, created_at, updated_at) "
                + "values (1, 'migration-test', 1, 'REQUIREMENT', 1, 'PENDING_REVIEW', 'legacy artifact', 1, "
                + "current_timestamp, current_timestamp)");
        execute(connection, "insert into delivery_executions "
                + "(id, platform_id, round_id, kind, status, command, created_at, updated_at) values "
                + "(1, 'migration-test', 1, 'TEST', 'PENDING', 'mvn test', current_timestamp, current_timestamp)");
        execute(connection, "insert into project_provisionings "
                + "(id, platform_id, idempotency_key, request_fingerprint, status, checkpoint, project_id, "
                + "workspace_id, session_id, created_at, updated_at) values (1, 'migration-test', 'legacy-key', "
                + "'fingerprint', 'SUBMITTED', 'VALIDATING', 1, 1, 'legacy-session', current_timestamp, current_timestamp)");
        execute(connection, "insert into nexum_session_bindings "
                + "(id, platform_id, project_id, workspace_id, scenario_key, session_id, text_model_id, "
                + "multimodal_model_id, model_snapshot, created_at, updated_at) values (1, 'migration-test', 1, 1, "
                + "'delivery', 'legacy-session', 1, 2, '{}', current_timestamp, current_timestamp)");
        execute(connection, "insert into delivery_idempotency_records "
                + "(id, platform_id, operation, idempotency_key, request_fingerprint, round_id, created_at, updated_at) "
                + "values (1, 'migration-test', 'GENERATE', 'legacy-request', 'fingerprint', 1, current_timestamp, current_timestamp)");
    }

    private void execute(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
    }

    private int count(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement(); ResultSet result = statement.executeQuery(sql)) {
            result.next();
            return result.getInt(1);
        }
    }

    private String columnType(Connection connection, String table, String column) throws SQLException {
        try (var query = connection.prepareStatement(
                "select data_type from information_schema.columns "
                        + "where upper(table_name) = upper(?) and upper(column_name) = upper(?)")) {
            query.setString(1, table);
            query.setString(2, column);
            try (ResultSet result = query.executeQuery()) {
                result.next();
                return result.getString(1);
            }
        }
    }
}
